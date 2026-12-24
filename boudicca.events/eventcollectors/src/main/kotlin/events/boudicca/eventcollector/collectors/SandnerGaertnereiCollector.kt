package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.api.eventcollector.util.structuredEvent
import base.boudicca.dateparser.dateparser.DateParser
import base.boudicca.dateparser.dateparser.DateParserResult
import base.boudicca.model.structured.StructuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.findTimeRange
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.toDatePair
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.time.LocalDate

class SandnerGaertnereiCollector : TwoStepEventCollector<SandnerGaertnereiCollector.UnparsedEvent>("sandnergaertnerei") {
    private val fetcher = FetcherFactory.newFetcher()
    private val baseUrl = "https://www.sandner-gaertnerei.at"
    private val dateRegex = Regex("\\d{1,2}\\. \\p{L}+ 20\\d{2}$")

    // the list also includes all past events
    override fun getAllUnparsedEvents(): List<UnparsedEvent> =
        fetcher
            .fetchUrlAndParse("$baseUrl/termine/")
            .select("li:has(strong a[href])")
            .mapNotNull { parseListEntry(it) }
            .filter { !it.date.isBefore(LocalDate.now(VIENNA_ZONE)) }

    private fun parseListEntry(entry: Element): UnparsedEvent? {
        val link = entry.selectFirst("strong a[href]")!!
        val date = dateRegex.find(entry.text().trim())?.value ?: return null
        return UnparsedEvent(
            link.text(),
            link.absUrl("href"),
            DateParser
                .parse(date)
                .single()
                .startDate
                .toLocalDate(),
        )
    }

    override fun parseMultipleStructuredEvents(event: UnparsedEvent): List<StructuredEvent?> {
        val slug = event.url.removeSuffix("/").substringAfterLast("/")
        val post = parseJson(fetcher.fetchUrl("$baseUrl/wp-json/wp/v2/posts?slug=$slug")).firstOrNull()
        val content = Jsoup.parse(post?.path("content")?.textOrNull("rendered") ?: "", event.url).body()
        val dates = toDatePair(event.date, findTimeRange(content.text()))

        return structuredEvent(event.name, DateParserResult(listOf(dates))) {
            withProperty(SemanticKeys.URL_PROPERTY, event.url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(event.url))
            withDescription(content)
            withProperty(
                SemanticKeys.PICTURE_URL_PROPERTY,
                post
                    ?.path("yoast_head_json")
                    ?.path("og_image")
                    ?.firstOrNull()
                    ?.textOrNull("url"),
            )
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Sandner Gärtnerei")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Sandner Gärtnerei")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, baseUrl)
            withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, "Stiftstraße 3a, 4490 St. Florian")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "St. Florian")
        }
    }

    data class UnparsedEvent(
        val name: String,
        val url: String,
        val date: LocalDate,
    )
}
