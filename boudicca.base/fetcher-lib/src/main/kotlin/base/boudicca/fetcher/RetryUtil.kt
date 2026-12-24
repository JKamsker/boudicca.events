package base.boudicca.fetcher

import io.github.oshai.kotlinlogging.KLogger
import java.time.Duration
import kotlin.random.Random

internal const val MAX_ATTEMPTS = 5
private const val JITTER_FACTOR = 0.25
private val FIRST_BACKOFF = Duration.ofMinutes(1)
private val MAX_BACKOFF = Duration.ofMinutes(30)

/**
 * exponential backoff: 1, 2, 4, 8, ... minutes, up to 30 minutes. adds up to 25% on top, so that not all clients retry at the same time
 * @param failedAttempts how many attempts already failed, starting with 1
 * @param random a random number between 0 and 1
 */
internal fun calcBackoff(
    failedAttempts: Int,
    random: Double,
): Long {
    val backoff = exponential(FIRST_BACKOFF, failedAttempts - 1, MAX_BACKOFF).toMillis()
    return backoff + (backoff * JITTER_FACTOR * random).toLong()
}

internal fun exponential(
    first: Duration,
    doublings: Int,
    max: Duration,
): Duration {
    var result = first
    repeat(doublings) {
        if (result >= max) return max
        result = result.multipliedBy(2)
    }
    return minOf(result, max)
}

fun <T> retry(
    logger: KLogger,
    function: () -> T,
): T = retry(logger, { Thread.sleep(it) }, function)

/**
 * retries with an exponential backoff. use this for our own services, requests to other servers should use the [Fetcher] or [RequestExecutor]
 */
fun <T> retry(
    logger: KLogger,
    sleeper: Sleeper,
    function: () -> T,
): T {
    var failedAttempts = 0
    while (true) {
        try {
            return function()
        } catch (e: Exception) {
            failedAttempts++
            if (failedAttempts >= MAX_ATTEMPTS || e is InterruptedException) {
                throw e
            }
            val backoff = calcBackoff(failedAttempts, Random.nextDouble())
            logger.info(e) { "exception caught, retrying in ${Duration.ofMillis(backoff).toSeconds()} seconds" }
            sleeper.sleep(backoff)
        }
    }
}
