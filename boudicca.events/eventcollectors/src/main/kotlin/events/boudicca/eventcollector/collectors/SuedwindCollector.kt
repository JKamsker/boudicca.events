package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Document
import tools.jackson.databind.JsonNode
import java.time.LocalDate

class SuedwindCollector : TwoStepEventCollector<JsonNode>("suedwind") {
    private val fetcher = FetcherFactory.newFetcher()
    private val pageSize = 50

    override fun getAllUnparsedEvents(): List<JsonNode> {
        val events = mutableListOf<JsonNode>()
        // the list is sorted by "multiple days or not" first, and then by date, and includes the archive
        var start = 0
        do {
            val page = fetchPage(start)
            val upcomingEvents = page.filter { !getDate(it).isBefore(LocalDate.now(VIENNA_ZONE)) }
            events.addAll(upcomingEvents)
            start += pageSize
        } while (upcomingEvents.isNotEmpty())
        return events
    }

    private fun fetchPage(start: Int): List<JsonNode> {
        val response =
            fetcher.fetchUrlPost(
                "https://www.suedwind.at/wp-json/is_event/list",
                "application/json",
                """{"draw":1,"start":$start,"length":$pageSize,"search":{"value":"","attrs":{}}}""",
            )
        return parseJson(response).path("data").toList()
    }

    private fun getDate(event: JsonNode): LocalDate =
        LocalDate.of(
            event.textOrNull("year")!!.toInt(),
            event.textOrNull("month_number")!!.toInt(),
            event.textOrNull("day")!!.toInt(),
        )

    override fun parseMultipleStructuredEvents(event: JsonNode): List<StructuredEvent?> {
        val url = event.textOrNull("permalink")!!
        val eventSite = fetcher.fetchUrlAndParse(url)

        return structuredEvent(event.textOrNull("title")!!, parseDates(eventSite, getDate(event).year)) {
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.TYPE_PROPERTY, event.textOrNull("calender"))
            withDescription(eventSite.select(".et_pb_post_content"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, event.textOrNull("img"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Südwind")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, eventSite.selectFirst(".venue-name")?.text())
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, eventSite.selectFirst(".venue_town")?.text())
            withProperty(
                SemanticKeys.LOCATION_ADDRESS_PROPERTY,
                listOfNotNull(eventSite.selectFirst(".venue_street"), eventSite.selectFirst(".venue_number")).joinToString(" ") { it.text() },
            )
        }
    }

    /**
     * there are three formats:
     * 21. Jänner 2027 18:30 - 21:00
     * 21. Jänner 2027
     * 18. Jänner 08:00 - 12. Februar 2027 12:00
     */
    private fun parseDates(
        eventSite: Document,
        startYear: Int,
    ): DateParserResult {
        val text = eventSite.selectFirst(".event-info-container .occurrence .range")!!.text()
        val parts = text.split(" - ")
        if (parts.size == 2 && !parts[0].contains(startYear.toString())) {
            val startWithYear = parts[0].replaceFirst(Regex("(\\d+\\. \\p{L}+)"), "$1 $startYear")
            val end = DateParser.parse(parts[1]).single().startDate
            return DateParserResult(listOf(DateParser.parse(startWithYear).single().copy(endDate = end)))
        }
        return DateParser.parse(text)
    }
}
