package base.boudicca.fetcher

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.InstantSource
import java.time.ZoneId
import java.util.concurrent.Callable

class FetcherTest {
    private val instantSource =
        object : InstantSource {
            var instant = Instant.now()

            fun setMillis(long: Long) {
                instant = Instant.ofEpochMilli(long)
            }

            fun addMillis(long: Long) {
                instant = Instant.ofEpochMilli(millis() + long)
            }

            override fun instant(): Instant = instant
        }

    private val httpClientWrapper =
        object : HttpClientWrapper {
            var callback: Callable<Pair<Int, String>> = Callable { throw IllegalStateException("not initialized") }

            var lastHeaders: Map<String, String> = emptyMap()

            override fun doGet(url: String): Pair<Int, String> = callback.call()

            override fun doGet(
                url: String,
                headers: Map<String, String>,
            ): Pair<Int, String> {
                lastHeaders = headers
                return callback.call()
            }

            override fun doPost(
                url: String,
                contentType: String,
                content: String,
            ): Pair<Int, String> = callback.call()
        }

    private val fetcher =
        Fetcher(
            httpClient = httpClientWrapper,
            requestExecutor = createRequestExecutor(),
        )

    private fun createRequestExecutor(fixedDelay: Long? = null) =
        RequestExecutor(
            fixedDelay = fixedDelay,
            hostRegistry = HostRegistry(),
            clock = instantSource.withZone(ZoneId.systemDefault()),
            sleeper = { instantSource.addMillis(it) },
            random = { 0.0 },
        )

    @BeforeEach
    fun setup() {
        httpClientWrapper.callback = Callable { throw IllegalStateException("not initialized") }
        instantSource.setMillis(0)
    }

    @Test
    fun testGetWithHeaders() {
        httpClientWrapper.callback = Callable { Pair(200, "OK") }
        val body = fetcher.fetchUrl("url", mapOf("Accept" to "text/calendar"))
        assertEquals("OK", body)
        assertEquals(mapOf("Accept" to "text/calendar"), httpClientWrapper.lastHeaders)
    }

    @Test
    fun testSimpleGet() {
        httpClientWrapper.callback = Callable { Pair(200, "OK") }
        val body = fetcher.fetchUrl("url")
        assertEquals("OK", body)
    }

    @Test
    fun testSimpleFailException() {
        httpClientWrapper.callback = Callable { error("intentional exception") }
        assertThrows<RuntimeException> {
            fetcher.fetchUrl("url")
        }
    }

    @Test
    fun testSimpleFailResponseCode() {
        httpClientWrapper.callback = Callable { Pair(400, "FAILED") }
        assertThrows<RuntimeException> {
            fetcher.fetchUrl("url")
        }
    }

    @Test
    fun testSimpleWait() {
        httpClientWrapper.callback =
            Callable {
                instantSource.addMillis(100)
                Pair(200, "OK")
            }
        fetcher.fetchUrl("url")
        assertEquals(100, instantSource.millis())
        fetcher.fetchUrl("url")
        // 1000 waittime + 100 for the call
        assertEquals(1200, instantSource.millis())
    }

    @Test
    fun testMinOneSecondWait() {
        httpClientWrapper.callback =
            Callable {
                instantSource.addMillis(10) // really fast server
                Pair(200, "OK")
            }
        fetcher.fetchUrl("url")
        assertEquals(10, instantSource.millis())
        fetcher.fetchUrl("url")
        // 1000 waittime + 10 for the call
        assertEquals(1020, instantSource.millis())
    }

    @Test
    fun test150PercentMSWait() {
        httpClientWrapper.callback =
            Callable {
                instantSource.addMillis(1000)
                Pair(200, "OK")
            }
        fetcher.fetchUrl("url")
        assertEquals(1000, instantSource.millis())
        fetcher.fetchUrl("url")
        // 1500 waittime + 1000 for the call
        assertEquals(3500, instantSource.millis())
    }

    @Test
    fun testRetryOnSecond() {
        var count = 0
        httpClientWrapper.callback =
            Callable {
                if (count++ == 0) {
                    Pair(503, "FAILED")
                } else {
                    Pair(200, "OK")
                }
            }
        val response = fetcher.fetchUrl("url")
        assertEquals("OK", response)
    }

    @Test
    fun testRetryTimingsSecond() {
        var count = 0
        httpClientWrapper.callback =
            Callable {
                instantSource.addMillis(150)
                if (count++ == 1) {
                    Pair(503, "FAILED")
                } else {
                    Pair(200, "OK")
                }
            }
        val response = fetcher.fetchUrl("url")
        assertEquals("OK", response)
        val response2 = fetcher.fetchUrl("url")
        assertEquals("OK", response2)
        // 150 first fetch + 1000 waittime + 150 second fetch fail + 60000 for retry + 150 second fetch success
        assertEquals(61450, instantSource.millis())
    }

    @Test
    fun testManualSetDelay() {
        val customFetcher =
            Fetcher(
                httpClient = httpClientWrapper,
                requestExecutor = createRequestExecutor(fixedDelay = 6789),
            )
        httpClientWrapper.callback =
            Callable {
                Pair(200, "OK")
            }
        assertEquals(0, instantSource.millis())
        customFetcher.fetchUrl("url")
        assertEquals(6789, instantSource.millis())
    }

    @Test
    fun testNoCache() {
        var count = 0
        httpClientWrapper.callback =
            Callable {
                count++
                Pair(200, "OK")
            }
        assertEquals(0, count)
        fetcher.fetchUrl("url")
        assertEquals(1, count)
        fetcher.fetchUrl("url")
        assertEquals(2, count)
    }

    @Test
    fun testCache() {
        var count = 0
        val fetcher =
            Fetcher(
                httpClient = httpClientWrapper,
                requestExecutor = createRequestExecutor(),
                fetcherCache = InMemoryFetcherCache(),
            )
        httpClientWrapper.callback =
            Callable {
                count++
                Pair(200, "OK")
            }
        assertEquals(0, count)
        fetcher.fetchUrl("url")
        assertEquals(1, count)
        fetcher.fetchUrl("url")
        assertEquals(1, count)
    }
}
