package base.boudicca.fetcher

import io.github.oshai.kotlinlogging.KotlinLogging
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.trace.SpanKind
import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.instrumentation.javahttpclient.JavaHttpClientTelemetry
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.time.Clock
import java.time.Duration
import java.util.zip.GZIPInputStream
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedTrustManager
import kotlin.jvm.optionals.getOrNull

/**
 * fetches websites and apis without overloading them, see [RequestExecutor] for how the delays and retries work. this class is thread-safe
 *
 * @param manualSetDelay if set then it will always wait for that many milliseconds before a request, instead of the automatic delay
 */
@Suppress("detekt:LongParameterList")
class Fetcher(
    // TODO refactor this mess into a fetcherconfig object or something like that
    manualSetDelay: Long? = null,
    private val userAgent: String = Constants.USER_AGENT,
    clock: Clock = Clock.systemDefaultZone(),
    sleeper: Sleeper = Sleeper { ms -> Thread.sleep(ms) },
    private val otel: OpenTelemetry = GlobalOpenTelemetry.get(),
    private val ignoreCerts: Boolean = false,
    private val httpClient: HttpClientWrapper = createDefaultHttpClientWrapper(userAgent, ignoreCerts, otel),
    private val eventListeners: List<FetcherEventListener> = emptyList(),
    private val fetcherCache: FetcherCache = NoopFetcherCache,
    disableRetries: Boolean = false,
    private val requestExecutor: RequestExecutor =
        RequestExecutor(
            fixedDelay = manualSetDelay,
            maxAttempts = if (disableRetries) 1 else MAX_ATTEMPTS,
            clock = clock,
            sleeper = sleeper,
        ),
) {
    private val logger = KotlinLogging.logger {}
    private val tracer = otel.getTracer("fetcher")

    fun fetchUrl(url: String): String =
        fetch("GET", url, url, null) {
            httpClient.doGet(url)
        }

    /**
     * same as [fetchUrl], but sends additional http headers, for example "Accept"
     */
    fun fetchUrl(
        url: String,
        headers: Map<String, String>,
    ): String {
        val encodedHeaders = headers.entries.joinToString("&") { (name, value) -> encode(name) + "=" + encode(value) }
        return fetch("GET", "$url|$encodedHeaders", url, null) {
            httpClient.doGet(url, headers)
        }
    }

    private fun encode(text: String) = URLEncoder.encode(text, Charsets.UTF_8)

    fun fetchUrlPost(
        url: String,
        contentType: String,
        content: String,
    ): String =
        fetch("POST", "$url|$contentType|$content", url, content) {
            httpClient.doPost(url, contentType, content)
        }

    private fun fetch(
        httpMethod: String,
        cacheKey: String,
        url: String,
        content: String?,
        executeRequestAction: () -> Pair<Int, String>,
    ): String {
        val span =
            tracer
                .spanBuilder("fetcher")
                .setSpanKind(SpanKind.CLIENT)
                .setAttribute("http.request.method", httpMethod)
                .setAttribute("url.full", url)
                .startSpan()
        try {
            span.makeCurrent().use {
                val cachedEntry = getFromCache(cacheKey)
                span.setAttribute("from_cache", cachedEntry != null)
                val response = cachedEntry ?: requestExecutor.withHostLock(url) { fetchAndCache(cacheKey, url, content, executeRequestAction) }
                span.setStatus(StatusCode.OK)
                return response
            }
        } catch (e: Exception) {
            span.setStatus(StatusCode.ERROR)
            throw e
        } finally {
            span.end()
        }
    }

    private fun getFromCache(cacheKey: String): String? {
        val entry = fetcherCache.getEntryOrNull(cacheKey) ?: return null
        logger.debug { "Using cached entry for Key: $cacheKey" }
        return entry
    }

    private fun fetchAndCache(
        cacheKey: String,
        url: String,
        content: String?,
        executeRequestAction: () -> Pair<Int, String>,
    ): String {
        // someone else could have fetched it while we were waiting for the lock
        getFromCache(cacheKey)?.let { return it }

        val response = requestExecutor.execute(url) { executeRequest(url, content, executeRequestAction) }
        fetcherCache.putEntry(cacheKey, response)
        logger.debug { "Added new entry to cache with Key: $cacheKey" }
        return response
    }

    private fun executeRequest(
        url: String,
        content: String?,
        executeRequestAction: () -> Pair<Int, String>,
    ): String {
        eventListeners.forEach { it.callStarted(url, content) }
        val response =
            try {
                executeRequestAction()
            } catch (e: Exception) {
                val statusCode = (e as? FetcherException)?.statusCode ?: -1
                eventListeners.forEach { it.callEnded(statusCode) }
                throw e
            }
        eventListeners.forEach { it.callEnded(response.first) }
        if (response.first != HttpURLConnection.HTTP_OK) {
            throw FetcherException("request to $url failed with status code ${response.first}", response.first)
        }
        return response.second
    }
}

private fun createDefaultHttpClientWrapper(
    userAgent: String,
    ignoreCerts: Boolean,
    otel: OpenTelemetry,
): HttpClientWrapper {
    val httpClientBuilder =
        HttpClient
            .newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
    if (ignoreCerts) {
        httpClientBuilder.sslContext(getMockSSLContext())
    }

    val httpClient =
        JavaHttpClientTelemetry
            .builder(otel)
            .build()
            .wrap(httpClientBuilder.build())

    return object : HttpClientWrapper {
        override fun doGet(url: String): Pair<Int, String> = doGet(url, emptyMap())

        override fun doGet(
            url: String,
            headers: Map<String, String>,
        ): Pair<Int, String> {
            val requestBuilder =
                HttpRequest
                    .newBuilder(URI.create(url))
                    .GET()
                    .timeout(Duration.ofMinutes(5))
                    .header("User-Agent", userAgent)
            headers.forEach { (name, value) -> requestBuilder.header(name, value) }
            return doRequest(requestBuilder.build())
        }

        override fun doPost(
            url: String,
            contentType: String,
            content: String,
        ): Pair<Int, String> {
            val request =
                HttpRequest
                    .newBuilder(URI.create(url))
                    .POST(BodyPublishers.ofString(content))
                    .timeout(Duration.ofMinutes(5))
                    .header("User-Agent", userAgent)
                    .header("Content-Type", contentType)
                    .build()

            return doRequest(request)
        }

        private fun doRequest(request: HttpRequest): Pair<Int, String> {
            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray())
            if (response.statusCode() != HttpURLConnection.HTTP_OK) {
                throw FetcherException(
                    "request to ${request.uri()} failed with status code ${response.statusCode()}",
                    response.statusCode(),
                    parseRetryAfter(response.headers().firstValue("Retry-After").getOrNull()),
                )
            }
            val stringBody =
                if (isGzippedCompressed(response)) {
                    val gzipInputStream = GZIPInputStream(ByteArrayInputStream(response.body()))
                    val unzippedBytes = gzipInputStream.readAllBytes()
                    String(unzippedBytes)
                } else {
                    String(response.body())
                }
            return Pair(response.statusCode(), stringBody)
        }

        private fun isGzippedCompressed(response: HttpResponse<ByteArray>): Boolean =
            response.headers().firstValue("content-encoding").getOrNull() == "gzip" ||
                response.headers().firstValue("Content-Encoding").getOrNull() == "gzip"
    }
}

private fun getMockSSLContext(): SSLContext? {
    val sslContext = SSLContext.getInstance("TLS")
    sslContext.init(null, arrayOf<TrustManager?>(DummyTrustManager), SecureRandom())
    return sslContext
}

object DummyTrustManager : X509ExtendedTrustManager() {
    override fun checkClientTrusted(
        chain: Array<out X509Certificate?>?,
        authType: String?,
    ) {
        // do nothing
    }

    override fun checkServerTrusted(
        chain: Array<out X509Certificate?>?,
        authType: String?,
    ) {
        // do nothing
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = Array(0) { throw IllegalStateException("will not be called, kotlin is weird?") }

    override fun checkClientTrusted(
        chain: Array<out X509Certificate?>?,
        authType: String?,
        socket: Socket?,
    ) {
        // do nothing
    }

    override fun checkServerTrusted(
        chain: Array<out X509Certificate?>?,
        authType: String?,
        socket: Socket?,
    ) {
        // do nothing
    }

    override fun checkClientTrusted(
        chain: Array<out X509Certificate?>?,
        authType: String?,
        engine: SSLEngine?,
    ) {
        // do nothing
    }

    override fun checkServerTrusted(
        chain: Array<out X509Certificate?>?,
        authType: String?,
        engine: SSLEngine?,
    ) {
        // do nothing
    }
}
