package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.collectors.util.IcalParser
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.isUpcoming

/**
 * the calendar of all austrian repair cafés
 */
class OffinneCollector : TwoStepEventCollector<StructuredEvent>("offinne") {
    private val fetcher = FetcherFactory.newFetcher()
    private val icalUrl = "https://www.offinne.at/events.ics"

    // the location is only available on the event page, but does not change for multiple dates of the same repair café, so save some requests
    private val locationCache = mutableMapOf<String, Location>()

    override fun getAllUnparsedEvents(): List<StructuredEvent> =
        IcalParser
            .parseAndMapToEvents(fetcher.fetchUrl(icalUrl))
            .filter { isUpcoming(it.startDate) }

    override fun parseStructuredEvent(event: StructuredEvent): StructuredEvent {
        val url = event.getProperty(SemanticKeys.URL_PROPERTY).first().second
        val location = locationCache.getOrPut(event.name) { fetchLocation(url.toString()) }
        return event
            .toBuilder()
            .apply {
                withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url.toString(), icalUrl))
                withProperty(SemanticKeys.TYPE_PROPERTY, "repaircafe")
                withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location.name)
                withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, location.city)
                withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, location.address)
            }.build()
    }

    private fun fetchLocation(url: String): Location {
        val lines =
            fetcher
                .fetchUrlAndParse(url)
                .select(".entry-content")
                .first()
                ?.wholeText()
                ?.lines()
                ?: emptyList()
        // "1020 Wien 2 – Navigation"
        val place = findValue(lines, "Ort:")?.substringBefore(" – ")?.trim()
        val street = findValue(lines, "Strasse:")
        return Location(
            findValue(lines, "Haus:"),
            place?.replace(Regex("^\\d{4}\\s+|\\s+\\d+$"), ""),
            listOfNotNull(street, place).joinToString(", "),
        )
    }

    private fun findValue(
        lines: List<String>,
        prefix: String,
    ): String? =
        lines
            .map { it.trim() }
            .firstOrNull { it.startsWith(prefix) }
            ?.removePrefix(prefix)
            ?.trim()
            ?.ifEmpty { null }

    override fun cleanup() {
        locationCache.clear()
    }

    private data class Location(
        val name: String?,
        val city: String?,
        val address: String,
    )
}
