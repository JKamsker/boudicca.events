package base.boudicca.api.eventcollector.collectors

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.collectors.util.IcalParser
import base.boudicca.fetcher.Fetcher
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.util.Optional

class ConfigurableIcalCollectorTest {
    private val fetcher =
        mockk<Fetcher> {
            every { fetchUrl("url1") } returns ical("one")
            every { fetchUrl("url2") } returns ical("two")
        }

    @Test
    fun shouldCollectAllUrlsAndAddProperties() {
        val collector =
            ConfigurableIcalCollector(
                name = "test",
                icalUrls = listOf("url1", "url2"),
                additionalProperties = { withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "city of " + it.summary.value) },
                fetcher = fetcher,
            )

        val events = collector.collectEvents()

        assertThat(collector.getName()).isEqualTo("test")
        assertThat(events.map { it.name }).containsExactly("one", "two")
        assertThat(events.map { it.data[SemanticKeys.LOCATION_CITY] }).containsExactly("city of one", "city of two")
    }

    @Test
    fun shouldUseEventMapperForFiltering() {
        val collector =
            ConfigurableIcalCollector(
                name = "test",
                icalUrls = listOf("url1", "url2"),
                eventMapper = { if (it.summary.value == "one") Optional.empty() else IcalParser.mapVEventToEvent(it) },
                fetcher = fetcher,
            )

        assertThat(collector.collectEvents().map { it.name }).containsExactly("two")
    }

    private fun ical(name: String) =
        listOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:test",
            "BEGIN:VEVENT",
            "UID:$name",
            "DTSTAMP:20261224T000000Z",
            "DTSTART:20991224T180000Z",
            "SUMMARY:$name",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
}
