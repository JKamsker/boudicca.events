package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import tools.jackson.databind.JsonNode
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

class MaestroCollector : TwoStepEventCollector<JsonNode>("maestro") {
    private val fetcher = FetcherFactory.newFetcher()
    private val baseUrl = "https://www.maestro-linz.com"
    private val eventsUrl = "$baseUrl/veranstaltungen"

    override fun getAllUnparsedEvents(): List<JsonNode> = parseJson(fetcher.fetchUrl("$eventsUrl?format=json")).path("upcoming").toList()

    override fun parseStructuredEvent(event: JsonNode): StructuredEvent {
        val url = baseUrl + event.textOrNull("fullUrl")!!

        return structuredEvent(event.textOrNull("title")!!, parseDate(event, "startDate")!!) {
            withProperty(SemanticKeys.ENDDATE_PROPERTY, parseDate(event, "endDate"))
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url, eventsUrl))
            withDescription(getDescription(event))
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, event.textOrNull("assetUrl"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Maestro")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Maestro")
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, baseUrl)
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Linz")
        }
    }

    private fun getDescription(event: JsonNode): Element {
        val description = Jsoup.parse(event.textOrNull("body") ?: "", baseUrl)
        description.select("style, script").remove()
        if (description.text().isNotBlank()) {
            return description.body()
        }
        return Jsoup.parse(event.textOrNull("excerpt") ?: "", baseUrl).body()
    }

    private fun parseDate(
        event: JsonNode,
        fieldName: String,
    ): OffsetDateTime? =
        event.textOrNull(fieldName)?.let {
            Instant
                .ofEpochMilli(it.toLong())
                .truncatedTo(ChronoUnit.MINUTES) // they contain random milliseconds
                .atZone(VIENNA_ZONE)
                .toOffsetDateTime()
        }
}
