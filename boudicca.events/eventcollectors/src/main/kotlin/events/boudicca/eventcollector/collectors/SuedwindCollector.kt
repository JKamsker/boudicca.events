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
import events.boudicca.eventcollector.util.onlyUpcoming
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.withDescription
import tools.jackson.databind.JsonNode
import java.time.LocalDate

class SuedwindCollector : TwoStepEventCollector<JsonNode>("suedwind") {
    private val fetcher = FetcherFactory.newFetcher()
    private val pageSize = 50
    private val dayAndMonthRegex = Regex("(\\d+)\\. (\\p{L}+)")
    private val startRegex = Regex("(\\d+)\\. ?(\\p{L}*) ?(\\d{4})?")

    override fun getAllUnparsedEvents(): List<JsonNode> {
        val events = mutableListOf<JsonNode>()
        // the list includes the whole archive and is only roughly sorted by date, so stop at the first page with only old events
        var start = 0
        do {
            val page = fetchPage(start)
            val upcomingEvents = page.filter { couldBeUpcoming(it) }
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

    // the list only contains the start date, so events with multiple days could still be running
    private fun couldBeUpcoming(event: JsonNode): Boolean {
        val today = LocalDate.now(VIENNA_ZONE)
        val earliestStart = if (event.textOrNull("is_multi") == "1") today.minusMonths(MAX_DURATION_MONTHS) else today
        return !getDate(event).isBefore(earliestStart)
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
        val dateText = eventSite.selectFirst(".event-info-container .occurrence .range")!!.text()

        return structuredEvent(
            event.textOrNull("title")!!,
            parseDates(dateText, getDate(event).year).onlyUpcoming(),
        ) {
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
     * there are multiple formats, where the start leaves out everything which is the same as in the end:
     * 21. Jänner 2027 18:30 - 21:00
     * 21. Jänner 2027
     * 18. Jänner 08:00 - 12. Februar 2027 12:00
     * 9. - 13. November 2026
     */
    internal fun parseDates(
        text: String,
        startYear: Int,
    ): DateParserResult {
        val parts = text.split(" - ")
        val endMonth =
            parts
                .last()
                .let { dayAndMonthRegex.find(it) }
                ?.groupValues
                ?.get(2)
        if (parts.size != 2 || endMonth == null) {
            return DateParser.parse(text)
        }

        val (day, month, year) = startRegex.find(parts[0])!!.destructured
        val time = parts[0].substringAfterLast(" ").takeIf { it.contains(":") } ?: ""
        val start = "$day. ${month.ifEmpty { endMonth }} ${year.ifEmpty { startYear.toString() }} $time".trim()
        val end = DateParser.parse(parts[1]).single().startDate
        return DateParserResult(listOf(DateParser.parse(start).single().copy(endDate = end)))
    }

    companion object {
        private const val MAX_DURATION_MONTHS = 6L
    }
}
