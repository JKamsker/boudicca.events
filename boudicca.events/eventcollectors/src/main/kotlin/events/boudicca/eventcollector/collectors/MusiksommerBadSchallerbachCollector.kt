package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.onlyUpcoming
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Document

class MusiksommerBadSchallerbachCollector : TwoStepEventCollector<String>("musiksommerbadschallerbach") {
    private val fetcher = FetcherFactory.newFetcher()

    override fun getAllUnparsedEvents(): List<String> =
        fetcher
            .fetchUrlAndParse("https://www.musiksommerbadschallerbach.at/programm/")
            .select("h1.main-title a[href]")
            .map { it.absUrl("href") }
            .distinct()

    override fun parseMultipleStructuredEvents(event: String): List<StructuredEvent?> {
        val eventSite = fetcher.fetchUrlAndParse(event)
        val dates = DateParser.parse(eventSite.select("#reservation h2.date").text(), getMeta(eventSite, "Beginn") ?: "").onlyUpcoming()

        return structuredEvent(eventSite.select("#reservation h1.title").text(), dates) {
            withProperty(SemanticKeys.URL_PROPERTY, event)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event))
            withProperty(SemanticKeys.TYPE_PROPERTY, "concert")
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
            withProperty(SemanticKeys.CONCERT_GENRE_PROPERTY, eventSite.select(".genre .tag").joinToString(", ") { it.text() })
            withDescription(eventSite.select("main .highlight"), eventSite.select("main .protagonists .entry"), eventSite.select("main .post-content"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, eventSite.selectFirst("meta[property=og:image]")?.attr("content"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Musiksommer Bad Schallerbach")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, getMeta(eventSite, "Location"))
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, getMeta(eventSite, "Ort") ?: "Bad Schallerbach")
        }
    }

    private fun getMeta(
        eventSite: Document,
        title: String,
    ): String? =
        eventSite
            .select("main .meta .item")
            .firstOrNull { it.select(".title").text() == title }
            ?.selectFirst(".val")
            ?.text()
            ?.ifEmpty { null }
}
