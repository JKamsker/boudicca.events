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
import org.jsoup.nodes.Element

/**
 * concerts of the two jazz clubs "Alturfahr" and "Donaupark", which share one website
 */
class JazzpointCollector : TwoStepEventCollector<Element>("jazzpoint") {
    private val fetcher = FetcherFactory.newFetcher()
    private val overviewUrls =
        listOf(
            "https://www.jazzpoint.at/alturfahr/ue_alturfahr.php",
            "https://www.jazzpoint.at/donaupark/ue_donaupark.php",
        )

    override fun getAllUnparsedEvents(): List<Element> =
        overviewUrls
            .flatMap { fetcher.fetchUrlAndParse(it).select("div.contentarea div.article") }
            .filter { it.selectFirst("h1 a[href]") != null }

    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        val link = event.selectFirst("h1 a[href]")!!
        val url = link.absUrl("href")
        val eventSite = fetcher.fetchUrlAndParse(url)
        val image = eventSite.selectFirst("div.contentarea img[src*=/images/]")
        val imageText = image?.attr("alt") ?: ""
        val location = event.select("h3").text().split(" - ")

        return structuredEvent(link.text(), DateParser.parse(event.select("h2").text())) {
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url, event.baseUri()))
            withProperty(SemanticKeys.TYPE_PROPERTY, "concert")
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
            withProperty(SemanticKeys.CONCERT_GENRE_PROPERTY, "Jazz")
            withDescription(eventSite.select("div.contentarea > p"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.absUrl("src"))
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, imageText)
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, imageText.substringAfter("©", "Jazzpoint").trim())
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location.first())
            withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, location.drop(1).joinToString(", "))
        }
    }
}
