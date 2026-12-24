package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.TextProperty
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.fetchUrlAndParse
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * the viennese sections of the Alpenverein have their own website, everything else is collected by the AlpenvereinCollector
 */
class AlpenvereinWienCollector : TwoStepEventCollector<Element>("alpenvereinwien") {
    private val fetcher = FetcherFactory.newFetcher(manualSetDelay = 1000) // there are nearly 100 pages, and the server starts to return errors if we are too fast
    private val searchUrl = "https://programm.alpenverein.wien/lv-wien/programm/suchergebnis.php"
    private val maxPages = 300 // just to make sure we do not loop endlessly

    override fun getAllUnparsedEvents(): List<Element> {
        val events = mutableMapOf<String, Element>()
        for (page in 1..maxPages) {
            val newEvents = fetchPage(page).associateBy { getUrl(it) }.filterKeys { !events.containsKey(it) }
            if (newEvents.isEmpty()) {
                break
            }
            events.putAll(newEvents)
        }
        return events.values.toList()
    }

    private fun fetchPage(page: Int): List<Element> {
        val formatter = DateTimeFormatter.ofPattern("dd.MM.uuuu")
        val from = LocalDate.now(VIENNA_ZONE)
        val dateFilter = "kurssuche_von=${from.format(formatter)}&kurssuche_bis=${from.plusYears(1).format(formatter)}&kurssuche_beginnt=2"
        return fetcher
            .fetchUrlAndParse("$searchUrl?page=$page&zv=&von=1&what=1&back=0&$dateFilter")
            .select("li.listEntry:has(a[href*=veranstaltungId])")
    }

    private fun getUrl(event: Element): String =
        event
            .selectFirst("a[href*=veranstaltungId]")!!
            .absUrl("href")
            .substringBefore("&zv=")

    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        val statusAndActivity = event.select(".listEntryInner > div:last-child > div:last-child > div").map { it.text() }
        if (statusAndActivity.firstOrNull() == "abgesagt") {
            return emptyList()
        }

        val url = getUrl(event)
        val title = event.selectFirst("span.listEntryTitle")!!
        // either the place or a more detailed description
        val subtitle = title.nextSibling()?.outerHtml()?.let { Parser.unescapeEntities(it, false).trim() }
        val dates = DateParser.parse(event.select("strong").text().substringBefore("("))
        val image = event.selectFirst(".listEntryThumbnailOuter img")

        return structuredEvent(listOfNotNull(title.text(), subtitle?.ifEmpty { null }).joinToString(" - "), dates) {
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.SPORT)
            withProperty(SemanticKeys.TYPE_PROPERTY, "sport")
            withProperty(TextProperty("sport.participation"), "active")
            withProperty(SemanticKeys.TAGS_PROPERTY, statusAndActivity.drop(1).filter { it.isNotBlank() })
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.absUrl("src")?.ifEmpty { null })
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, image?.attr("alt"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Alpenverein")
        }
    }
}
