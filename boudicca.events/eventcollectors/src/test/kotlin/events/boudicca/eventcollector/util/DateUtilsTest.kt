package events.boudicca.eventcollector.util

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime

class DateUtilsTest {
    @ParameterizedTest
    @CsvSource(
        "24, 12, 2026-12-24",
        "8, 1, 2027-01-08",
        "1, 12, 2026-12-01", // a few days in the past is not next year
        "1, 11, 2027-11-01",
        "29, 2, 2027-02-28",
    )
    fun shouldInferYear(
        day: Int,
        month: Int,
        expected: LocalDate,
    ) {
        assertThat(inferUpcomingDate(day, month, LocalDate.of(2026, 12, 24))).isEqualTo(expected)
    }

    @Test
    fun shouldInferYearInJanuary() {
        assertThat(inferUpcomingDate(28, 12, LocalDate.of(2027, 1, 5))).isEqualTo(LocalDate.of(2026, 12, 28))
        assertThat(inferUpcomingDate(28, 11, LocalDate.of(2027, 1, 5))).isEqualTo(LocalDate.of(2027, 11, 28))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "Mo 28.12.2026, 19 Uhr, Flieger | 19:00 |",
            "ab 19.30 Uhr | 19:30 |",
            "5. Februar 2027 von 15 bis 22 Uhr | 15:00 | 22:00",
            "Sa 9.1.2027, 11.00 - 22.00 Uhr | 11:00 | 22:00",
            "Von 10:00 bis 13:00 Uhr | 10:00 | 13:00",
            "Dienstag, 05.01.2027 20:30 Uhr Einlass: 19:00 Uhr | 20:30 |",
            "bis 24 Uhr | 00:00 |",
            "jeden Dienstag | |",
        ],
    )
    fun shouldFindTimeRange(
        text: String,
        start: LocalTime?,
        end: LocalTime?,
    ) {
        assertThat(findTimeRange(text)).isEqualTo(Pair(start, end))
    }

    @Test
    fun shouldEndOnNextDay() {
        val dates = toDatePair(LocalDate.of(2027, 1, 8), Pair(LocalTime.of(22, 0), LocalTime.of(4, 0)))
        assertThat(dates.startDate).isEqualTo(OffsetDateTime.parse("2027-01-08T22:00+01:00"))
        assertThat(dates.endDate).isEqualTo(OffsetDateTime.parse("2027-01-09T04:00+01:00"))
        assertThat(toDatePair(LocalDate.of(2027, 1, 8), Pair(null, null)).endDate).isNull()
    }

    @Test
    fun shouldDetectUpcomingEvents() {
        val today = LocalDate.of(2026, 12, 24)
        val yesterday = OffsetDateTime.parse("2026-12-23T19:00+01:00")
        assertThat(isUpcoming(yesterday, null, today)).isEqualTo(false)
        assertThat(isUpcoming(yesterday, yesterday.plusDays(3), today)).isEqualTo(true)
        assertThat(isUpcoming(yesterday.plusHours(6), null, today)).isEqualTo(true)
    }
}
