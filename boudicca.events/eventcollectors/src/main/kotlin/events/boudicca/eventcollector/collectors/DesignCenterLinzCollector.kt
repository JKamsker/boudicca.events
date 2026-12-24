package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import org.jsoup.nodes.Element

class DesignCenterLinzCollector : TwoStepEventCollector<Element>("designcenterlinz") {
    private val fetcher = FetcherFactory.newFetcher()
    private val url = "https://www.design-center.at/veranstaltungen"

    override fun getAllUnparsedEvents(): List<Element> =
        fetcher
            .fetchUrlAndParse(url)
            .select(".grid-item:not(.private):not(.canceled)")
            .filter { it.selectFirst(".component-event-block") != null }

    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        val eventUrl = event.selectFirst("a.link[href]")?.absUrl("href") ?: url
        return structuredEvent(event.select("h2.event-title").text(), parseDates(event)) {
            withProperty(SemanticKeys.URL_PROPERTY, eventUrl)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, event.selectFirst("img.event-logo")?.absUrl("src"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Design Center Linz")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Design Center")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.design-center.at/")
            withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, "Europaplatz 1, 4020 Linz")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Linz")
        }
    }

    private fun parseDates(event: Element): DateParserResult {
        // the year is only available as a css class
        val year = event.classNames().first { it.matches(Regex("20\\d\\d")) }
        val start = DateParser.parse(event.select(".from-date .day.mobile-only").text() + " " + year)
        val to = event.select(".to-date .day.mobile-only").text()
        if (to.isBlank()) {
            return start
        }
        val end = DateParser.parse("$to $year").single().startDate
        return DateParserResult(listOf(start.single().copy(endDate = end)))
    }
}
