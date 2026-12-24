package base.boudicca.fetcher

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration

/**
 * tests the default http client with a real server
 */
class FetcherHttpTest {
    private lateinit var server: HttpServer
    private val statusCodes = ArrayDeque<Int>()
    private val sleeps = mutableListOf<Long>()
    private val reportedStatusCodes = mutableListOf<Int>()

    private val fetcher =
        Fetcher(
            eventListeners =
                listOf(
                    object : FetcherEventListener {
                        override fun callStarted(
                            url: String,
                            content: String?,
                        ) = Unit

                        override fun callEnded(responseCode: Int) {
                            reportedStatusCodes.add(responseCode)
                        }
                    },
                ),
            requestExecutor = RequestExecutor(hostRegistry = HostRegistry(), sleeper = { sleeps.add(it) }, random = { 0.0 }),
        )

    @BeforeEach
    fun startServer() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            val bytes = "body".toByteArray()
            exchange.responseHeaders.add("Retry-After", "90")
            exchange.sendResponseHeaders(statusCodes.removeFirst(), bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @AfterEach
    fun stopServer() {
        server.stop(0)
    }

    private fun fetch() = fetcher.fetchUrl("http://${server.address.hostString}:${server.address.port}/")

    @Test
    fun shouldWaitAsLongAsTheServerSays() {
        statusCodes.addAll(listOf(429, 200))
        assertEquals("body", fetch())
        assertEquals(listOf(Duration.ofSeconds(90).toMillis()), sleeps)
        assertEquals(listOf(429, 200), reportedStatusCodes)
    }

    @Test
    fun shouldNotRetryDeadLinks() {
        statusCodes.add(404)
        assertEquals(404, assertThrows<FetcherException> { fetch() }.statusCode)
        assertEquals(listOf(404), reportedStatusCodes)
    }
}
