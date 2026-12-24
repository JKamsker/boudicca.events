package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.fetchUrlAndParse
import org.jsoup.nodes.Element
import java.time.OffsetDateTime

class Szene1Collector : TwoStepEventCollector<Element>("szene1") {
    private val fetcher = FetcherFactory.newFetcher()
    private val baseUrl = "https://www.szene1.at"
    private val maxPages = 100 // just to make sure we do not loop endlessly

    override fun getAllUnparsedEvents(): List<Element> {
        val events = mutableListOf<Element>()
        for (page in 1..maxPages) {
            val document = fetcher.fetchUrlAndParse("$baseUrl/events/?page=$page")
            events.addAll(document.select("li.s1e-row"))
            if (document.selectFirst("a.s1e-more") == null) {
                break
            }
        }
        return events.distinctBy { it.select("h3.s1e-name a").attr("href") }
    }

    override fun parseMultipleStructuredEvents(event: Element): List<StructuredEvent?> {
        // "Schwarzl See, Unterpremstätten"
        val location = event.select(".s1e-where").text()
        val city = location.substringAfterLast(", ", "")
        if (Regex("\\(\\w{1,2}\\)$").containsMatchIn(city)) {
            return emptyList() // only events outside of austria have a country, like "Passau (D)"
        }
        val link = event.selectFirst("h3.s1e-name a[href]")!!
        val url = link.absUrl("href")

        return listOf(
            structuredEvent(link.text(), OffsetDateTime.parse(event.select("time").attr("datetime"))) {
                withProperty(SemanticKeys.URL_PROPERTY, url)
                withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
                withProperty(SemanticKeys.TAGS_PROPERTY, event.select(".s1-tags a[data-tag]").map { it.attr("data-tag") }.ifEmpty { null })
                withProperty(SemanticKeys.PICTURE_URL_PROPERTY, event.selectFirst("a.s1e-flyer img")?.absUrl("src"))
                withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Szene1")
                withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location.substringBeforeLast(", "))
                withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, city)
            },
        )
    }
}
