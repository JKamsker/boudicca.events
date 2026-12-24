package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DatePair
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.findJsonLdEvent
import events.boudicca.eventcollector.util.findTimeRange
import events.boudicca.eventcollector.util.onlyUpcoming
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.toDatePair
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import tools.jackson.databind.JsonNode
import java.time.LocalDate
import java.time.OffsetDateTime

class WeLocallyCollector : TwoStepEventCollector<String>("welocally") {
    private val fetcher = FetcherFactory.newFetcher()
    private val baseUrl = "https://linz.welocally.at"

    override fun getAllUnparsedEvents(): List<String> {
        val events = mutableSetOf<String>()
        var page = 1
        do {
            val newEventsFound = events.addAll(fetchPage(page))
            page++
        } while (newEventsFound)
        return events.toList()
    }

    // the overview is only available as javascript, which replaces the html of the current page
    private fun fetchPage(page: Int): List<String> {
        val javascript =
            fetcher.fetchUrl(
                "$baseUrl/treffen?filter%5Bmeeting_type%5D=all&page=$page",
                mapOf("Accept" to "text/javascript", "X-Requested-With" to "XMLHttpRequest"),
            )
        return Regex("href=\\\\\"(/[\\w-]+/treffen/[\\w-]+)\\\\\"")
            .findAll(javascript)
            .map { baseUrl + it.groupValues[1] }
            .toList()
    }

    override fun parseMultipleStructuredEvents(event: String): List<StructuredEvent?> {
        val eventSite = fetcher.fetchUrlAndParse(event)
        val json = eventSite.findJsonLdEvent() ?: error("no event data found on $event")
        val location = json.path("location")
        val address = location.path("address")

        return structuredEvent(json.textOrNull("name")!!, parseDates(eventSite, json)) {
            withProperty(SemanticKeys.URL_PROPERTY, event)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event))
            withProperty(SemanticKeys.DESCRIPTION_TEXT_PROPERTY, json.textOrNull("description"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, json.path("image").firstOrNull()?.asString())
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, json.path("organizer").textOrNull("name") ?: "WeLocally")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location.textOrNull("name") ?: json.path("organizer").textOrNull("name"))
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, address.textOrNull("addressLocality"))
            withProperty(
                SemanticKeys.LOCATION_ADDRESS_PROPERTY,
                listOfNotNull(
                    address.textOrNull("streetAddress"),
                    listOfNotNull(address.textOrNull("postalCode"), address.textOrNull("addressLocality")).joinToString(" ").ifEmpty { null },
                ).joinToString(", "),
            )
        }
    }

    private fun parseDates(
        eventSite: Document,
        json: JsonNode,
    ): DateParserResult {
        val dates = eventSite.select(".dateTimeItem .dayYearTimes").map { parseDate(it) }
        if (dates.isNotEmpty()) {
            return DateParserResult(dates.distinct()).onlyUpcoming()
        }
        return DateParserResult(
            listOf(DatePair(OffsetDateTime.parse(json.textOrNull("startDate")), json.textOrNull("endDate")?.let { OffsetDateTime.parse(it) })),
        ).onlyUpcoming()
    }

    // "Samstag, 09. Jan. 2027 Von 10:00 bis 13:00 Uhr" or "Dienstag, 17. Jun. - Sonntag, 22. Jun. 2025 Täglich von 09:00 bis 19:00 Uhr"
    private fun parseDate(element: Element): DatePair {
        val times = findTimeRange(element.select(".time").text())
        val dateText = element.ownText()
        if (element.selectFirst(".till") == null) {
            return toDatePair(parseLocalDate(dateText), times)
        }

        val (startText, endText) = element.textNodes().map { it.text().trim() }.filter { it.isNotEmpty() }
        val endDate = parseLocalDate(endText)
        val hasYear = Regex("\\d{4}").containsMatchIn(startText)
        val startDate = parseLocalDate(if (hasYear) startText else "$startText ${endDate.year}").let { if (it.isAfter(endDate)) it.minusYears(1) else it }
        val lastDay = toDatePair(endDate, times)
        return DatePair(toDatePair(startDate, times).startDate, lastDay.endDate ?: lastDay.startDate)
    }

    private fun parseLocalDate(text: String): LocalDate =
        DateParser
            .parse(text)
            .single()
            .startDate
            .toLocalDate()
}
