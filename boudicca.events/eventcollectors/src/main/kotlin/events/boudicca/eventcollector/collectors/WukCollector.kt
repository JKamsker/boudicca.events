package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DatePair
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.findTimeRange
import events.boudicca.eventcollector.util.toDatePair
import events.boudicca.eventcollector.util.withDescription
import io.github.oshai.kotlinlogging.KotlinLogging
import org.jsoup.nodes.Element
import java.time.LocalDate

class WukCollector : TwoStepEventCollector<Element>("wuk") {
    private val logger = KotlinLogging.logger {}
    private val fetcher = FetcherFactory.newFetcher()

    override fun getAllUnparsedEvents(): List<Element> {
        val events = mutableListOf<Element>()
        val visitedPages = mutableSetOf<String>()
        var nextPage: String? = "https://www.wuk.at/programm/"
        while (nextPage != null && visitedPages.add(nextPage)) {
            val page = fetcher.fetchUrlAndParse(nextPage)
            events.addAll(page.select(".event-list-item-text-wrapper"))
            nextPage = page.selectFirst("a.ajax-loader[href]")?.absUrl("href")
        }
        // each page also contains all events of the previous pages
        return events.distinctBy { it.text() + it.selectFirst("h2 a[href]")?.attr("href") }
    }

    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        val link = event.selectFirst("h2 a[href]")!!
        val url = link.absUrl("href")
        // looks like "Mo 28.12.2026, 19 Uhr, Flieger"
        val dateAndRoom = event.select(".event-list-item-meta-info").text()
        val dates = parseDates(dateAndRoom)
        if (dates.dates.isEmpty()) {
            logger.info { "ignoring event without a concrete date: $url '$dateAndRoom'" }
            return emptyList()
        }

        val eventSite = fetcher.fetchUrlAndParse(url)
        val image = eventSite.selectFirst("main figure img")

        return structuredEvent(link.text(), dates) {
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.TYPE_PROPERTY, event.selectFirst(".theme-list-item")?.text())
            withProperty(SemanticKeys.TAGS_PROPERTY, event.select(".theme-list-item").map { it.text() })
            withDescription(eventSite.select("main .fce-text"))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.absUrl("src"))
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, image?.attr("alt"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, eventSite.selectFirst("main .figure-caption")?.text()?.ifEmpty { null } ?: "WUK")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "WUK")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.wuk.at/")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wien")
        }
    }

    /**
     * the dates are written by humans, so there are a lot of formats, for example:
     * Mo 28.12.2026, 19 Uhr
     * Do 14., Fr 15. & Sa 16. Januar 2027 | 19:30 Uhr
     * Mi 11.11.2026 bis So 31.01.2027
     * jeden Di und Fr (which we ignore)
     */
    internal fun parseDates(text: String): DateParserResult {
        val dates = findDates(text)
        val times = findTimeRange(text)
        if (dates.size == 2 && Regex("\\d{4}\\s+(bis|to|-|–)\\s").containsMatchIn(text)) {
            val start = toDatePair(dates[0], Pair(times.first, null)).startDate
            return DateParserResult(listOf(DatePair(start, toDatePair(dates[1], Pair(null, null)).startDate)))
        }
        return DateParserResult(dates.map { toDatePair(it, times) })
    }

    private fun findDates(text: String): List<LocalDate> =
        Regex("((?:\\d{1,2}\\.\\s*(?:,|&|und)\\s*\\p{L}{0,2}\\s*)*)(\\d{1,2})(?:\\.\\s?|\\s)(\\d{1,2}\\.|\\p{L}+\\s)\\s?(20\\d{2})")
            .findAll(text)
            .flatMap { match ->
                val (additionalDays, day, month) = match.destructured
                val year = match.groupValues[4]
                val lastDate =
                    DateParser
                        .parse("$day. $month $year")
                        .single()
                        .startDate
                        .toLocalDate()
                Regex("\\d+").findAll(additionalDays).map { lastDate.withDayOfMonth(it.value.toInt()) } + lastDate
            }.toList()
}
