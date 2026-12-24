package base.boudicca.fetcher

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class RequestExecutorTest {
    private var now = 0L
    private val clock =
        object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = this

            override fun instant(): Instant = Instant.ofEpochMilli(now)
        }
    private val sleeps = mutableListOf<Duration>()
    private val hostRegistry = HostRegistry()
    private val executor = createExecutor()
    private var requests = 0

    private fun createExecutor(
        maxAttempts: Int = 5,
        random: Double = 0.0,
    ) = RequestExecutor(
        maxAttempts = maxAttempts,
        hostRegistry = hostRegistry,
        clock = clock,
        sleeper = {
            sleeps.add(Duration.ofMillis(it))
            now += it
        },
        random = { random },
    )

    private fun fail(
        exception: Exception,
        url: String = "https://example.com/",
        executor: RequestExecutor = this.executor,
    ): Exception =
        assertThrows<Exception> {
            executor.execute(url) {
                requests++
                throw exception
            }
        }

    private fun minutes(vararg minutes: Long) = minutes.map { Duration.ofMinutes(it) }

    @Test
    fun shouldShareDelayBetweenExecutorsForTheSameHost() {
        executor.execute("https://www.example.com/a") { }
        createExecutor().execute("https://other.com/") { }
        assertEquals(emptyList<Duration>(), sleeps)
        createExecutor().execute("http://example.com/b") { }
        assertEquals(listOf(Duration.ofSeconds(1)), sleeps)
    }

    @Test
    fun shouldRetryWithExponentialBackoffIfServerIsOverloaded() {
        fail(FetcherException("overloaded", 503))
        assertEquals(5, requests)
        assertEquals(minutes(1, 2, 4, 8), sleeps)
    }

    @Test
    fun shouldRetryWithExponentialBackoffIfServerIsNotReachable() {
        fail(IOException("connection reset"))
        assertEquals(minutes(1, 2, 4, 8), sleeps)
    }

    @Test
    fun shouldAddJitterToBackoff() {
        fail(IOException("connection reset"), executor = createExecutor(maxAttempts = 2, random = 1.0))
        assertEquals(listOf(Duration.ofSeconds(75)), sleeps)
    }

    @ParameterizedTest
    @ValueSource(ints = [400, 401, 403, 404, 410])
    fun shouldNotRetryClientErrors(statusCode: Int) {
        repeat(5) { fail(FetcherException("client error", statusCode)) }
        assertEquals(5, requests) // so also not blocked
    }

    @Test
    fun shouldNotRetryInvalidUrls() {
        fail(IllegalArgumentException("invalid url"), url = "not a url")
        assertEquals(1, requests)
    }

    @Test
    fun shouldRetryInternalServerErrorsOnlyOnceAndNotBlockHost() {
        repeat(3) { fail(FetcherException("broken page", 500)) }
        assertEquals(6, requests)
    }

    @Test
    fun shouldRespectRetryAfter() {
        fail(FetcherException("slow down", 429, Duration.ofMinutes(3)))
        assertEquals(minutes(3, 3, 4, 8), sleeps)
    }

    @Test
    fun shouldNotContactHostUntilLongRetryAfterIsOver() {
        fail(FetcherException("slow down", 429, Duration.ofHours(1)))
        assertEquals(1, requests)
        assertEquals(emptyList<Duration>(), sleeps)

        assertThrows<FetcherException> { executor.execute("https://example.com/") { requests++ } }
        assertEquals(1, requests)

        now += Duration.ofHours(1).toMillis()
        executor.execute("https://example.com/") { requests++ }
        assertEquals(2, requests)
    }

    @Test
    fun shouldBlockHostAfterTooManyErrors() {
        repeat(2) { fail(IOException("down")) }
        assertEquals(10, requests)

        fail(IOException("down"))
        assertEquals(10, requests)
        executor.execute("https://other.com/") { } // other hosts are not affected

        // only try once if it works again, and wait longer if not
        now += Duration.ofMinutes(30).toMillis()
        fail(IOException("down"))
        assertEquals(11, requests)
        now += Duration.ofMinutes(59).toMillis()
        fail(IOException("down"))
        assertEquals(11, requests)

        now += Duration.ofMinutes(1).toMillis()
        assertEquals("OK", executor.execute("https://example.com/") { "OK" })
        fail(IOException("down"))
        assertEquals(16, requests) // success did reset everything
    }

    @Test
    fun shouldNeitherRetryNorBlockIfRetriesAreDisabled() {
        val executor = createExecutor(maxAttempts = 1)
        repeat(5) { fail(IOException("down"), executor = executor) }
        assertEquals(5, requests)
        assertTrue(sleeps.all { it <= Duration.ofSeconds(1) })
    }

    @Test
    fun shouldOnlySendOneRequestAtATimeToTheSameHost() {
        val running = AtomicInteger()
        var overlapping = false
        Executors.newVirtualThreadPerTaskExecutor().use { threads ->
            repeat(10) {
                threads.submit {
                    executor.execute("https://example.com/") {
                        if (running.incrementAndGet() > 1) overlapping = true
                        Thread.sleep(5)
                        running.decrementAndGet()
                    }
                }
            }
        }
        assertFalse(overlapping)
        assertEquals(9, sleeps.size)
    }

    @Test
    fun shouldParseRetryAfter() {
        val now = Instant.parse("2027-01-01T10:00:00Z")
        assertEquals(Duration.ofSeconds(120), parseRetryAfter("120", now))
        assertEquals(Duration.ofMinutes(5), parseRetryAfter("Fri, 01 Jan 2027 10:05:00 GMT", now))
        assertEquals(null, parseRetryAfter("Fri, 01 Jan 2027 09:00:00 GMT", now))
        assertEquals(null, parseRetryAfter("soon", now))
        assertEquals(null, parseRetryAfter(null, now))
    }
}
