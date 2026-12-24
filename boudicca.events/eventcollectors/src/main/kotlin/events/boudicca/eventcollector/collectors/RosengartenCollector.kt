package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.findTimeRange
import events.boudicca.eventcollector.util.onlyUpcoming
import events.boudicca.eventcollector.util.toDatePair
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Element

class RosengartenCollector : TwoStepEventCollector<Element>("rosengarten") {
    private val fetcher = FetcherFactory.newFetcher()
    private val url = "https://www.rosengarten.cc/"

    // each event is a row with the four columns image, title, date+location and tickets
    override fun getAllUnparsedEvents(): List<Element> =
        fetcher
            .fetchUrlAndParse(url)
            .select(".elementor-inner-section")
            .filter { it.select(".elementor-col-25").size == 4 }

    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        val columns = event.select(".elementor-col-25")
        val (imageColumn, titleColumn, dateColumn) = columns
        val ticketColumn = columns[3]
        val image = imageColumn.selectFirst("img")
        val (dateAndTime, location) = dateColumn.select("h3").map { it.text() }
        val isAtRosengarten = location.contains("Rosengarten")

        return structuredEvent(titleColumn.select("h3").text(), parseDates(dateAndTime)) {
            withProperty(SemanticKeys.URL_PROPERTY, ticketColumn.selectFirst("a.elementor-button[href]")?.absUrl("href") ?: url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withDescription(titleColumn.select(".elementor-widget-text-editor"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.absUrl("src"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Rosengarten am Pöstlingberg")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, if (isAtRosengarten) "Rosengarten am Pöstlingberg" else location)
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, if (isAtRosengarten) url else null)
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Linz")
        }
    }

    // "mo, 12. juli 2027 beGinn: 19.30 uhr"
    private fun parseDates(text: String): DateParserResult {
        val date =
            DateParser
                .parse(text.lowercase().substringBefore("beginn"))
                .single()
                .startDate
                .toLocalDate()
        return DateParserResult(listOf(toDatePair(date, findTimeRange(text.lowercase().replace("uhr", "Uhr"))))).onlyUpcoming()
    }
}
