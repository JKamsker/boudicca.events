package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.TextProperty
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.format.UrlUtils
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Document
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * events of all upper austrian sections of the Alpenverein, for vienna see the AlpenvereinWienCollector
 */
class AlpenvereinCollector : TwoStepEventCollector<String>("alpenverein") {
    private val delay: Long = TimeUnit.SECONDS.toMillis(12) // they request a crawl-delay of 12 seconds
    private val fetcher = FetcherFactory.newFetcher(manualSetDelay = delay)

    private val overviewUrl = "https://www.alpenverein.at/ooe/termine/index.php"

    override fun getAllUnparsedEvents(): List<String> {
        val firstPage = fetcher.fetchUrlAndParse(overviewUrl)
        val lastPage =
            firstPage
                .select("div.pager a[href*=page=]")
                .mapNotNull {
                    Regex("page=(\\d+)")
                        .find(it.attr("href"))
                        ?.groupValues
                        ?.get(1)
                        ?.toInt()
                }.maxOrNull() ?: 1
        val otherPages = (2..lastPage).map { fetcher.fetchUrlAndParse("$overviewUrl?page=$it") }

        return (listOf(firstPage) + otherPages)
            .flatMap { it.select("h2.listEntryTitle a[href*=veranstaltungID]") }
            .map { normalizeUrl(it.attr("href")) }
            .distinct()
    }

    override fun parseMultipleStructuredEvents(event: String): List<StructuredEvent?>? {
        val eventSite = fetcher.fetchUrlAndParse(event)

        if (eventSite
                .select("div.blockContentInner")
                .text()
                .contains("Die Detailansicht der Veranstaltung kann nicht gefunden werden!")
        ) {
            return emptyList()
        }

        val name = eventSite.select("div.elementBoxSheet h2").text()
        val location = getLocation(eventSite)
        val (imgUrl, imgAltText) = getPictureUrlAndAltText(eventSite)

        return structuredEvent(name, parseDates(eventSite)) {
            withProperty(SemanticKeys.URL_PROPERTY, UrlUtils.parse(event))
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event))
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.SPORT)
            withProperty(SemanticKeys.TYPE_PROPERTY, "sport")
            withProperty(TextProperty("sport.participation"), "active")
            withDescription(eventSite.select("div.elementBoxSheet div.elementText"))
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, location?.takeIf { isCity(it) })
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location?.takeIf { !isCity(it) })
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, imgUrl)
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, imgAltText)
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Alpenverein")
        }
    }

    // the location is written by humans, most of the time it is a city, but sometimes it is a venue including its address
    private fun getLocation(eventSite: Document): String? =
        eventSite
            .select("div.elementBoxSheet dl#officeveranstaltung_ort1")
            .firstOrNull()
            ?.ownText()
            ?.ifBlank { null }

    private fun isCity(location: String): Boolean = Regex("[\\p{L} ./-]+").matches(location)

    private fun getPictureUrlAndAltText(eventSite: Document): Pair<URI?, String?> {
        var imageElements = eventSite.select("div.elementBoxSheet dl#officeveranstaltung_bild1 img")
        if (imageElements.isEmpty() || imageElements.attr("src").isBlank()) {
            imageElements = eventSite.select("a#logo img")
        }
        if (imageElements.isNotEmpty()) {
            val pictureUrl = imageElements.attr("src")
            val altText = imageElements.attr("alt")
            if (pictureUrl.isNotBlank()) {
                return Pair(UrlUtils.parse(normalizeUrl(pictureUrl)), altText)
            }
        }
        return Pair(null, null)
    }

    private fun parseDates(eventSite: Document): DateParserResult {
        val times = eventSite.select("div.elementBoxSheet dl#officeveranstaltung_zeitraum1 h3")
        val timeText =
            if (times.isNotEmpty()) {
                times.text()
            } else {
                eventSite.select("div.elementBoxSheet div.elementText > p.subline").text()
            }
        return DateParser.parse(timeText)
    }

    private fun normalizeUrl(url: String): String {
        val secureUrl = url.replace("http://", "https://")
        return if (secureUrl.startsWith("https://")) {
            secureUrl
        } else {
            "https://www.alpenverein.at$secureUrl"
        }
    }
}
