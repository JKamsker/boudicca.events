package events.boudicca.eventcollector.util

import base.boudicca.dateparser.dateparser.DatePair
import base.boudicca.dateparser.dateparser.DateParserResult
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay
import java.time.OffsetDateTime
import java.time.ZoneId

val VIENNA_ZONE: ZoneId = ZoneId.of("Europe/Vienna")

fun LocalDateTime.atVienna(): OffsetDateTime = this.atZone(VIENNA_ZONE).toOffsetDateTime()

/**
 * for sites which only list upcoming events and do not print the year. picks the next occurrence of the given day,
 * but events of the last month are still seen as "this year", since sites tend to not clean up immediately
 */
fun inferUpcomingDate(
    dayOfMonth: Int,
    month: Int,
    today: LocalDate = LocalDate.now(VIENNA_ZONE),
): LocalDate {
    val monthDay = MonthDay.of(month, dayOfMonth)
    val earliestDate = today.minusMonths(1)
    return (earliestDate.year..earliestDate.year + 1)
        .map { monthDay.atYear(it) }
        .first { !it.isBefore(earliestDate) }
}

/**
 * true if the event has not ended before today. for sites which also list their whole archive
 */
fun isUpcoming(
    startDate: OffsetDateTime,
    endDate: OffsetDateTime? = null,
    today: LocalDate = LocalDate.now(VIENNA_ZONE),
): Boolean = !(endDate ?: startDate).atZoneSameInstant(VIENNA_ZONE).toLocalDate().isBefore(today)

fun DateParserResult.onlyUpcoming(today: LocalDate = LocalDate.now(VIENNA_ZONE)): DateParserResult = DateParserResult(dates.filter { isUpcoming(it.startDate, it.endDate, today) })

private const val TIME_PATTERN = "(\\d{1,2})(?:[:.](\\d{2}))?"
private val timeRangeRegex = Regex("\\b$TIME_PATTERN\\s*(?:Uhr\\s*)?(?:-|–|bis)\\s*$TIME_PATTERN\\s*Uhr")
private val singleTimeRegex = Regex("\\b$TIME_PATTERN\\s*Uhr")

/**
 * finds the first time or time range in a text, like "19 Uhr", "ab 19.30 Uhr", "von 15 bis 22 Uhr" or "9:00 - 13:00 Uhr"
 * @return start time and end time, both can be null
 */
fun findTimeRange(text: String): Pair<LocalTime?, LocalTime?> {
    val rangeMatch = timeRangeRegex.find(text)
    val singleMatch = singleTimeRegex.find(text)
    if (rangeMatch != null && rangeMatch.range.first <= singleMatch!!.range.first) {
        val (start, end) = rangeMatch.groupValues.drop(1).chunked(2) { (hour, minute) -> toLocalTime(hour, minute) }
        return Pair(start, end)
    }
    return Pair(singleMatch?.destructured?.let { (hour, minute) -> toLocalTime(hour, minute) }, null)
}

private fun toLocalTime(
    hour: String,
    minute: String,
): LocalTime = LocalTime.of(hour.toInt() % HOURS_OF_DAY, minute.ifEmpty { "0" }.toInt()) // "24 Uhr" is a thing

private const val HOURS_OF_DAY = 24

/**
 * combines a date with the result of [findTimeRange]. events without a time start at midnight, and end times before the start time are on the next day
 */
fun toDatePair(
    date: LocalDate,
    times: Pair<LocalTime?, LocalTime?>,
): DatePair {
    val start = date.atTime(times.first ?: LocalTime.MIDNIGHT)
    val end = times.second?.let { date.atTime(it) }?.let { if (it.isAfter(start)) it else it.plusDays(1) }
    return DatePair(start.atVienna(), end?.atVienna())
}
