package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.atVienna
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.inferUpcomingDate
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.LocalTime

class GrelleForelleCollector : TwoStepEventCollector<Element>("grelleforelle") {
    private val fetcher = FetcherFactory.newFetcher()
    private val baseUrl = "https://www.grelleforelle.com/"

    // "15/01 FISH MARKET w/ Oscar Mulero"
    private val titleRegex = Regex("^(\\d{1,2})/(\\d{1,2})\\s+(.+)$")

    override fun getAllUnparsedEvents(): List<Element> =
        fetcher
            .fetchUrlAndParse(baseUrl)
            .select(".et_pb_portfolio_item")
            .filter { titleRegex.matches(it.select("h2").text()) }

    override fun parseStructuredEvent(event: Element): StructuredEvent {
        val link = event.selectFirst("h2 a[href]")!!
        val url = link.absUrl("href")
        val eventSite = fetcher.fetchUrlAndParse(url)
        val (day, month, name) = titleRegex.find(link.text())!!.destructured
        val startDate = inferUpcomingDate(day.toInt(), month.toInt()).atTime(findStartTime(eventSite)).atVienna()

        return structuredEvent(name.substringBefore(" | Grelle Forelle"), startDate) {
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.TYPE_PROPERTY, if (event.hasClass("project_category-live")) "concert" else "club")
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
            withDescription(eventSite.select("#main-content .et_pb_text"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, eventSite.selectFirst("#main-content .et_pb_image img")?.absUrl("src"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Grelle Forelle")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Grelle Forelle")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, baseUrl)
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wien")
        }
    }

    private fun findStartTime(eventSite: Document): LocalTime {
        val match = Regex("DOORS\\D{0,10}(\\d{1,2})[:.](\\d{2})").find(eventSite.select("#main-content").text().uppercase())
        return match?.destructured?.let { (hour, minute) -> LocalTime.of(hour.toInt() % 24, minute.toInt()) } ?: LocalTime.MIDNIGHT
    }
}
