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
import org.jsoup.nodes.Element
import java.time.LocalTime

/**
 * the club nights of the Chelsea, the concerts are collected by the ChelseaCollector
 */
class ChelseaClubCollector : TwoStepEventCollector<Element>("chelseaclub") {
    private val fetcher = FetcherFactory.newFetcher()
    private val url = "https://www.chelsea.co.at/clubs.php"
    private val startTime = LocalTime.of(21, 0) // their descriptions say "9 till dawn"

    override fun getAllUnparsedEvents(): List<Element> = fetcher.fetchUrlAndParse(url).select("table.termindetails")

    // each club night has a table with all upcoming dates and the dj for this night
    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        val name = event.select("div.band").text()
        return event.select("table.djline tr:not(.header)").mapNotNull { row ->
            val (day, month) = Regex("(\\d{1,2})\\.(\\d{1,2})\\.").find(row.text())?.destructured ?: return@mapNotNull null
            val dj = row.select("td").getOrNull(1)?.text()

            structuredEvent(name, inferUpcomingDate(day.toInt(), month.toInt()).atTime(startTime).atVienna()) {
                withProperty(SemanticKeys.URL_PROPERTY, url)
                withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
                withProperty(SemanticKeys.TYPE_PROPERTY, "club")
                withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
                withProperty(SemanticKeys.CONCERT_BANDLIST_PROPERTY, dj?.ifEmpty { null }?.let { listOf(it) })
                withDescription(event.select("div.text"))
                withProperty(SemanticKeys.PICTURE_URL_PROPERTY, event.selectFirst("img[src*=club]")?.absUrl("src"))
                withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Chelsea")
                withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Chelsea")
                withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.chelsea.co.at/")
                withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wien")
            }
        }
    }
}
