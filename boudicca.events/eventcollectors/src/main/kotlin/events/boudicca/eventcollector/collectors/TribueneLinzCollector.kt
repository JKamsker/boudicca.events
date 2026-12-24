package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.atVienna
import events.boudicca.eventcollector.util.fetchUrlAndParse
import events.boudicca.eventcollector.util.inferUpcomingDate
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.nodes.Element
import java.time.LocalTime

class TribueneLinzCollector : TwoStepEventCollector<Element>("tribuenelinz") {
    private val fetcher = FetcherFactory.newFetcher()
    private val url = "https://www.tribuene-linz.at/spielplan"

    // "FR 08.01. 19:30"
    private val dateRegex = Regex("(\\d{1,2})\\.(\\d{1,2})\\.\\s*(\\d{1,2})[:.](\\d{2})")

    override fun getAllUnparsedEvents(): List<Element> =
        fetcher
            .fetchUrlAndParse(url)
            .select("div.wixui-repeater__item")
            .filter { dateRegex.containsMatchIn(it.text()) }

    // each entry has the four text blocks: date, type, name and description
    override fun parseStructuredEvent(event: Element): StructuredEvent {
        val texts = event.select("[data-testid=richTextElement]").filter { it.text().isNotBlank() }
        val dateParts =
            dateRegex
                .find(texts[0].text())!!
                .groupValues
                .drop(1)
                .map { it.toInt() }
        val startDate = inferUpcomingDate(dateParts[0], dateParts[1]).atTime(LocalTime.of(dateParts[2], dateParts[3])).atVienna()
        val image = event.selectFirst(".wixui-image")

        return structuredEvent(texts[2].text(), startDate) {
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.TYPE_PROPERTY, "theater")
            withDescription(texts.drop(1).filterIndexed { index, _ -> index != 1 })
            // remove the parameters which resize the image to a thumbnail
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, image?.selectFirst("img")?.attr("src")?.substringBefore("/v1/"))
            withProperty(
                SemanticKeys.PICTURE_COPYRIGHT_PROPERTY,
                image
                    ?.attr("title")
                    ?.removePrefix("©")
                    ?.trim()
                    ?.ifEmpty { null } ?: "Tribüne Linz",
            )
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Tribüne Linz")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.tribuene-linz.at/")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Linz")
        }
    }
}
