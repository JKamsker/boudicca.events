package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.dateparser.dateparser.DatePair
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.atVienna
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.findJsonLdEvent
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import tools.jackson.databind.JsonNode
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * all events with free entry in linz
 */
class LinzTourismusCollector : TwoStepEventCollector<String>("linztourismus") {
    private val fetcher = FetcherFactory.newFetcher()
    private val allDayUrlRegex = Regex("/(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})")

    override fun getAllUnparsedEvents(): List<String> =
        fetcher
            .fetchUrlAndParse("https://www.linztourismus.at/freizeit/linz-entdecken/aktivitaeten/for-free/veranstaltungen")
            .select("li.event-search-result a.event-search-result-inner[href]")
            .map { it.absUrl("href").substringBefore("?") }
            .distinct()

    override fun parseStructuredEvent(event: String): StructuredEvent {
        val eventSite = fetcher.fetchUrlAndParse(event)
        val json = eventSite.findJsonLdEvent() ?: error("no event data found on $event")
        val location = json.path("location")
        val address = location.path("address")
        val description = Parser.unescapeEntities(json.textOrNull("description") ?: "", false)

        val dates = parseDates(event, json)

        return structuredEvent(Parser.unescapeEntities(json.textOrNull("name")!!, false), dates.startDate) {
            withProperty(SemanticKeys.ENDDATE_PROPERTY, dates.endDate)
            withProperty(SemanticKeys.URL_PROPERTY, event)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event))
            withDescription(Jsoup.parse(description, event).body())
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, json.path("image").firstOrNull()?.asString())
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Linz Tourismus")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location.textOrNull("name")?.let { Parser.unescapeEntities(it, false) })
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, address.textOrNull("addressLocality"))
            withProperty(
                SemanticKeys.LOCATION_ADDRESS_PROPERTY,
                listOfNotNull(
                    address.textOrNull("streetAddress"),
                    listOfNotNull(address.textOrNull("postalCode"), address.textOrNull("addressLocality")).joinToString(" "),
                ).joinToString(", "),
            )
        }
    }

    private fun parseDates(
        url: String,
        json: JsonNode,
    ): DatePair {
        val startDate = json.textOrNull("startDate")!!
        if (!startDate.contains("T")) {
            // events which last the whole day have the wrong date in the json (one day too early), but the correct one in the url
            val (day, month, year) = allDayUrlRegex.find(url)?.destructured ?: error("no date found in url $url")
            return DatePair(LocalDate.of(year.toInt(), month.toInt(), day.toInt()).atStartOfDay().atVienna())
        }
        return DatePair(parseDate(startDate), json.textOrNull("endDate")?.let { parseDate(it) })
    }

    private fun parseDate(date: String): OffsetDateTime = OffsetDateTime.parse(date).atZoneSameInstant(VIENNA_ZONE).toOffsetDateTime()
}
