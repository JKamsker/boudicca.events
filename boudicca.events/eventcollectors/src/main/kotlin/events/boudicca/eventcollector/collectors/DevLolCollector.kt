package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.Jsoup
import tools.jackson.databind.JsonNode
import java.time.Instant
import java.time.OffsetDateTime

/**
 * /dev/lol publish their events on https://kulturkarte.servus.at, which is a https://gancio.org/ instance.
 * we do not collect all events from there because most of the other events are already collected directly from their websites
 */
class DevLolCollector : TwoStepEventCollector<JsonNode>("devlol") {
    private val fetcher = FetcherFactory.newFetcher()
    private val baseUrl = "https://kulturkarte.servus.at"

    override fun getAllUnparsedEvents(): List<JsonNode> = parseJson(fetcher.fetchUrl("$baseUrl/api/events?tags=%2Fdev%2Flol")).toList()

    override fun parseStructuredEvent(event: JsonNode): StructuredEvent {
        val slug = event.textOrNull("slug")!!
        val url = "$baseUrl/event/$slug"
        val details = parseJson(fetcher.fetchUrl("$baseUrl/api/event/detail/$slug"))
        val media = event.path("media").firstOrNull()

        return structuredEvent(event.textOrNull("title")!!, parseDate(event, "start_datetime")!!) {
            withProperty(SemanticKeys.ENDDATE_PROPERTY, parseDate(event, "end_datetime"))
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.TECH)
            withProperty(SemanticKeys.TAGS_PROPERTY, event.path("tags").toList().map { it.asString() })
            withDescription(Jsoup.parse(details.textOrNull("description") ?: "", baseUrl).body())
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, media?.textOrNull("url")?.let { "$baseUrl/media/$it" })
            withProperty(SemanticKeys.PICTURE_ALT_TEXT_PROPERTY, media?.textOrNull("name"))
            withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "/dev/lol")
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, event.path("place").textOrNull("name"))
            withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, event.path("place").textOrNull("address"))
            withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://devlol.org/")
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Linz")
        }
    }

    private fun parseDate(
        event: JsonNode,
        fieldName: String,
    ): OffsetDateTime? = event.textOrNull(fieldName)?.let { Instant.ofEpochSecond(it.toLong()).atZone(VIENNA_ZONE).toOffsetDateTime() }
}
