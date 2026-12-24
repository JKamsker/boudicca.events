package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.withDescription

class PorgyAndBessCollector : TwoStepEventCollector<String>("porgyandbess") {
    private val fetcher = FetcherFactory.newFetcher()

    override fun getAllUnparsedEvents(): List<String> =
        fetcher
            .fetchUrlAndParse("https://www.porgy.at/events/upcoming")
            .select(".event_list_item .title a[href]")
            .map { it.absUrl("href") }
            .distinct()

    override fun parseMultipleStructuredEvents(event: String): List<StructuredEvent?> {
        val eventSite = fetcher.fetchUrlAndParse(event)
        val dates = DateParser.parse(eventSite.select(".event_detail .date").text(), eventSite.select(".event_detail .time").text())
        val image = eventSite.selectFirst(".event_detail a.fancybox img")
        val copyright = image?.attr("alt")?.substringAfter("©", "")?.trim()

        return structuredEvent(eventSite.select(".event_detail h2.title").text(), dates) {
            withProperty(SemanticKeys.URL_PROPERTY, event)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event))
            withProperty(SemanticKeys.TYPE_PROPERTY, "concert")
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
            withDescription(eventSite.select(".event_detail .beschreibung"), eventSite.select(".event_detail .besetzung"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.absUrl("src"))
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, image?.attr("alt"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, if (copyright.isNullOrEmpty()) "Porgy & Bess" else copyright)
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Porgy & Bess")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.porgy.at/")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wien")
        }
    }
}
