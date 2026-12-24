package base.boudicca.fetcher

import io.github.oshai.kotlinlogging.KotlinLogging
import java.net.HttpURLConnection
import java.time.Clock
import java.time.Duration
import kotlin.concurrent.withLock
import kotlin.random.Random

private const val DEFAULT_MIN_DELAY = 1000L
private const val DEFAULT_DELAY_FACTOR = 1.5
private const val MAX_ATTEMPTS_FOR_SERVER_ERRORS = 2
private const val FAILED_REQUESTS_BEFORE_BLOCK = 2
private const val HTTP_TOO_EARLY = 425
private const val HTTP_TOO_MANY_REQUESTS = 429
private val FIRST_BLOCK = Duration.ofMinutes(30)
private val MAX_BLOCK = Duration.ofHours(4)

// these tell us that the server is overloaded or down, all others are most likely a problem of this one url
private val OVERLOADED_STATUS_CODES =
    setOf(
        HttpURLConnection.HTTP_CLIENT_TIMEOUT,
        HTTP_TOO_EARLY,
        HTTP_TOO_MANY_REQUESTS,
        HttpURLConnection.HTTP_BAD_GATEWAY,
        HttpURLConnection.HTTP_UNAVAILABLE,
        HttpURLConnection.HTTP_GATEWAY_TIMEOUT,
    )

/**
 * executes requests in a way that is nice to the servers of other people:
 *  - there is only one request at a time to the same host, with a delay in between which gets longer if the server is slow
 *  - if the server is overloaded or not reachable the request is retried with an exponential backoff, or later if the server sent a "Retry-After"
 *  - requests which would only fail again, for example because of a 404, are not retried
 *  - if multiple requests in a row failed, even with all the retries, then the host is not contacted at all for some time
 *
 * this class is thread-safe
 *
 * @param minDelay the minimum time in milliseconds between two requests
 * @param delayFactor the delay is at least the duration of the last request multiplied by this factor
 * @param fixedDelay if set then it will always wait for that many milliseconds before a request, and ignore the other two delays
 * @param maxAttempts how often a request is tried, 1 disables the retries and also the blocking of hosts
 * @param random should return random numbers between 0 and 1
 */
@Suppress("detekt:LongParameterList")
class RequestExecutor(
    private val minDelay: Long = DEFAULT_MIN_DELAY,
    private val delayFactor: Double = DEFAULT_DELAY_FACTOR,
    private val fixedDelay: Long? = null,
    private val maxAttempts: Int = MAX_ATTEMPTS,
    private val hostRegistry: HostRegistry = HostRegistry.shared,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val sleeper: Sleeper = Sleeper { ms -> Thread.sleep(ms) },
    private val random: () -> Double = Random::nextDouble,
) {
    private val logger = KotlinLogging.logger {}

    /**
     * @param request has to throw a [FetcherException] with a status code if the server returned an error
     * @throws FetcherException if the host is currently blocked because of too many errors
     */
    fun <T> execute(
        url: String,
        request: () -> T,
    ): T {
        val host = hostRegistry.getHost(url)
        return host.lock.withLock {
            checkNotBlocked(host, url)
            waitForNextRequest(host)
            executeWithRetries(host, url, request)
        }
    }

    /**
     * makes sure that no one else sends a request to the host of this url while the function is running
     */
    internal fun <T> withHostLock(
        url: String,
        function: () -> T,
    ): T = hostRegistry.getHost(url).lock.withLock(function)

    private fun checkNotBlocked(
        host: HostState,
        url: String,
    ) {
        val remaining = host.blockedUntil - clock.millis()
        if (maxAttempts > 1 && remaining > 0) {
            throw FetcherException("did not request $url because ${host.name} had too many errors, next try in ${Duration.ofMillis(remaining).toSeconds()} seconds")
        }
    }

    private fun waitForNextRequest(host: HostState) {
        val lastRequestEnd = host.lastRequestEnd
        val waitTime =
            when {
                fixedDelay != null -> fixedDelay
                lastRequestEnd == null -> 0
                else -> lastRequestEnd + maxOf(minDelay, (host.lastRequestDuration * delayFactor).toLong()) - clock.millis()
            }
        if (waitTime > 0) {
            sleeper.sleep(waitTime)
        }
    }

    private fun <T> executeWithRetries(
        host: HostState,
        url: String,
        request: () -> T,
    ): T {
        var failedAttempts = 0
        while (true) {
            try {
                val result = executeOnce(host, request)
                host.failedRequestsInARow = 0
                return result
            } catch (e: Exception) {
                failedAttempts++
                val retryAfter = (e as? FetcherException)?.retryAfter?.toMillis() ?: 0
                if (failedAttempts >= getMaxAttempts(host, e) || retryAfter > FIRST_BLOCK.toMillis()) {
                    onRequestFailed(host, e, retryAfter)
                    throw e
                }
                val waitTime = maxOf(calcBackoff(failedAttempts, random()), retryAfter)
                logger.info { "request to $url failed, retrying in ${Duration.ofMillis(waitTime).toSeconds()} seconds: $e" }
                sleeper.sleep(waitTime)
            }
        }
    }

    private fun <T> executeOnce(
        host: HostState,
        request: () -> T,
    ): T {
        val start = clock.millis()
        try {
            return request()
        } finally {
            val end = clock.millis()
            host.lastRequestEnd = end
            host.lastRequestDuration = end - start
        }
    }

    private fun getMaxAttempts(
        host: HostState,
        e: Exception,
    ): Int {
        val statusCode = (e as? FetcherException)?.statusCode
        return when {
            host.failedRequestsInARow >= FAILED_REQUESTS_BEFORE_BLOCK -> 1 // it was blocked, so only check if it works again
            isHostProblem(e) -> maxAttempts
            statusCode != null && statusCode >= HttpURLConnection.HTTP_INTERNAL_ERROR -> minOf(maxAttempts, MAX_ATTEMPTS_FOR_SERVER_ERRORS)
            else -> 1
        }
    }

    private fun isHostProblem(e: Exception): Boolean =
        when (e) {
            is FetcherException -> e.statusCode in OVERLOADED_STATUS_CODES
            is IllegalArgumentException, is InterruptedException -> false // invalid urls, or we are shutting down
            else -> true
        }

    private fun onRequestFailed(
        host: HostState,
        e: Exception,
        retryAfter: Long,
    ) {
        if (!isHostProblem(e)) {
            return
        }
        host.failedRequestsInARow++
        val blocks = host.failedRequestsInARow - FAILED_REQUESTS_BEFORE_BLOCK
        val blockTime = if (blocks >= 0) exponential(FIRST_BLOCK, blocks, MAX_BLOCK).toMillis() else 0
        host.blockedUntil = clock.millis() + maxOf(blockTime, minOf(retryAfter, MAX_BLOCK.toMillis()))
        if (maxAttempts > 1 && host.blockedUntil > clock.millis()) {
            logger.warn { "${host.name} has too many errors, will not send any requests until ${clock.instant().plusMillis(host.blockedUntil - clock.millis())}" }
        }
    }
}
