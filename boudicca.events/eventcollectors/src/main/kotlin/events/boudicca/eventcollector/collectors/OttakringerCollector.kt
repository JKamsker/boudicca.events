package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Document

class OttakringerCollector : TwoStepEventCollector<String>("ottakringer") {
    private val fetcher = FetcherFactory.newFetcher()

    override fun getAllUnparsedEvents(): List<String> =
        fetcher
            .fetchUrlAndParse("https://www.ottakringerbrauerei.at/de/events-locations/eventkalender/")
            .select("a.event-calendar-item__button[href]")
            .map { it.absUrl("href") }
            .distinct()

    override fun parseMultipleStructuredEvents(event: String): List<StructuredEvent?> {
        val eventSite = fetcher.fetchUrlAndParse(event)
        val image = eventSite.selectFirst(".event-detail__visuals__img img")

        return structuredEvent(eventSite.select("h1.event-detail__title").text(), parseDates(eventSite)) {
            withProperty(SemanticKeys.URL_PROPERTY, event)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event))
            withDescription(eventSite.select(".event-detail__text"))
            // srcset looks like "https://... 760w, https://... 1080w"
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.attr("data-srcset")?.trim()?.substringBefore(" "))
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, image?.attr("alt"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Ottakringer Brauerei")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Ottakringer Brauerei")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.ottakringerbrauerei.at/")
            withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, "Ottakringer Platz 1, 1160 Wien")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wien")
        }
    }

    private fun parseDates(eventSite: Document): DateParserResult {
        val dates = eventSite.select(".event-detail__uptitle").text().split(" - ")
        val startTime =
            eventSite
                .select(".event-detail__icons .label")
                .firstNotNullOfOrNull { Regex("\\d{1,2}[:.]\\d{2}").find(it.text()) }
                ?.value
                ?.replace('.', ':')
        val start = DateParser.parse(listOfNotNull(dates.first(), startTime))
        if (dates.size == 1) {
            return start
        }
        val end = DateParser.parse(dates.last())
        return DateParserResult(listOf(start.single().copy(endDate = end.single().startDate)))
    }
}
