package events.boudicca.eventcollector.collectors

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.OffsetDateTime

class SuedwindCollectorTest {
    @ParameterizedTest
    @CsvSource(
        "21. Jänner 2027 18:30 - 21:00, 2027-01-21T18:30+01:00, 2027-01-21T21:00+01:00",
        "21. Jänner 2027, 2027-01-21T00:00+01:00,",
        "18. Jänner 08:00 - 12. Februar 2027 12:00, 2027-01-18T08:00+01:00, 2027-02-12T12:00+01:00",
        "9. - 13. November 2027, 2027-11-09T00:00+01:00, 2027-11-13T00:00+01:00",
        "27. 16:00 - 29. November 2027 18:00, 2027-11-27T16:00+01:00, 2027-11-29T18:00+01:00",
        "28. Dezember 2027 - 3. Jänner 2028, 2027-12-28T00:00+01:00, 2028-01-03T00:00+01:00",
    )
    fun shouldParseDates(
        text: String,
        start: OffsetDateTime,
        end: OffsetDateTime?,
    ) {
        val date = SuedwindCollector().parseDates(text, 2027).single()
        assertThat(date.startDate).isEqualTo(start)
        assertThat(date.endDate).isEqualTo(end)
    }
}
