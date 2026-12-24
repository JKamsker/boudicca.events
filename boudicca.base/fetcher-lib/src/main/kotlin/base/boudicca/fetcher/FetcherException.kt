package base.boudicca.fetcher

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * @param statusCode the http status code if the server did answer
 * @param retryAfter how long the server told us to wait before the next request
 */
class FetcherException(
    reason: String,
    val statusCode: Int? = null,
    val retryAfter: Duration? = null,
) : RuntimeException(reason)

/**
 * @param value the value of a "Retry-After" header, which can either be the seconds to wait or a http date
 * @return null if it is missing, invalid, or in the past
 */
fun parseRetryAfter(
    value: String?,
    now: Instant = Instant.now(),
): Duration? {
    val seconds = value?.trim()?.toLongOrNull()
    val duration =
        when {
            value == null -> null
            seconds != null -> Duration.ofSeconds(seconds)
            else ->
                try {
                    Duration.between(now, ZonedDateTime.parse(value.trim(), DateTimeFormatter.RFC_1123_DATE_TIME))
                } catch (_: DateTimeException) {
                    null
                }
        }
    return duration?.takeIf { it.isPositive }
}
