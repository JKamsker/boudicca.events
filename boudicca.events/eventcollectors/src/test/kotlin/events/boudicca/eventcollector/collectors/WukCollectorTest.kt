package events.boudicca.eventcollector.collectors

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

class WukCollectorTest {
    @Test
    fun shouldParseSingleDate() {
        assertThat(parse("Mo 28.12.2026, 19 Uhr, Flieger")).containsExactly("2026-12-28T19:00+01:00")
        assertThat(parse("Do 31.12.2026, ab 23 Uhr, Foyer")).containsExactly("2026-12-31T23:00+01:00")
        assertThat(parse("Sa 9.1.2027, 11.00 - 22.00 Uhr, Projektraum")).containsExactly("2027-01-09T11:00+01:00 - 2027-01-09T22:00+01:00")
        assertThat(parse("Fr 15.1.2027, 9.00 - 12.00 Uhr, 1050 | Bräuhausgasse")).containsExactly("2027-01-15T09:00+01:00 - 2027-01-15T12:00+01:00")
    }

    @Test
    fun shouldParseListOfDates() {
        assertThat(parse("Do 14., Fr 15. & Sa 16. Januar 2027 | 19:30 Uhr, Saal"))
            .containsExactly("2027-01-14T19:30+01:00", "2027-01-15T19:30+01:00", "2027-01-16T19:30+01:00")
        assertThat(parse("Do 7. & Fr 8. Januar 2027 | 19:30 Uhr, Saal")).containsExactly("2027-01-07T19:30+01:00", "2027-01-08T19:30+01:00")
    }

    @Test
    fun shouldParseDateWithMissingPeriod() {
        assertThat(parse("Do 28., Fr 29. & Sa 30 Januar 2027 | 19:30 Uhr, Saal"))
            .containsExactly("2027-01-28T19:30+01:00", "2027-01-29T19:30+01:00", "2027-01-30T19:30+01:00")
    }

    @Test
    fun shouldParseDateRange() {
        assertThat(parse("Mi 11.11.2026 bis So 31.01.2027, Kunstzelle im Hof")).containsExactly("2026-11-11T00:00+01:00 - 2027-01-31T00:00+01:00")
    }

    @Test
    fun shouldIgnoreTextWithoutDate() {
        assertThat(parse("jeden Di und Fr im WUK abholen, Informationsbüro")).isEmpty()
        assertThat(parse("Sat., December 26 to Wed., December 30, WSB-Studio")).isEmpty()
    }

    private fun parse(text: String) = WukCollector().parseDates(text).dates.map { listOfNotNull(it.startDate, it.endDate).joinToString(" - ") }
}
