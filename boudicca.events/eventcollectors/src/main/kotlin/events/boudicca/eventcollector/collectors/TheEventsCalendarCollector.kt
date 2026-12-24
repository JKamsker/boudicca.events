package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.StructuredEventBuilder
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.atVienna
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.Jsoup
import tools.jackson.databind.JsonNode
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * base class for websites which use the wordpress plugin "The Events Calendar", which comes with a nice rest api
 * @param baseUrl url of the website, without "/wp-json"
 */
abstract class TheEventsCalendarCollector(
    name: String,
    private val baseUrl: String,
) : TwoStepEventCollector<JsonNode>(name) {
    private val fetcher = FetcherFactory.newFetcher()

    override fun getAllUnparsedEvents(): List<JsonNode> {
        val firstPage = fetchPage(1)
        val otherPages = (2..firstPage.path("total_pages").asInt(1)).map { fetchPage(it) }
        return (listOf(firstPage) + otherPages).flatMap { it.path("events").toList() }
    }

    private fun fetchPage(page: Int): JsonNode = parseJson(fetcher.fetchUrl("$baseUrl/wp-json/tribe/events/v1/events?per_page=50&page=$page"))

    override fun parseStructuredEvent(event: JsonNode): StructuredEvent {
        val url = event.textOrNull("url")!!
        val startDate = parseDate(event.textOrNull("start_date")!!)
        // the plugin sets the endDate to the startDate if it was not specified
        val endDate = event.textOrNull("end_date")?.let { parseDate(it) }?.takeIf { it.isAfter(startDate) }

        return structuredEvent(Jsoup.parse(event.textOrNull("title")!!).text(), startDate) {
            withProperty(SemanticKeys.ENDDATE_PROPERTY, endDate)
            withProperty(SemanticKeys.URL_PROPERTY, url)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            withDescription(Jsoup.parse(event.textOrNull("description") ?: "", url).body())
            withProperty(SemanticKeys.PICTURE_URL_PROPERTY, event.path("image").textOrNull("url"))
            withProperty(SemanticKeys.TAGS_PROPERTY, getNames(event, "tags").ifEmpty { null })
            withVenue(event.path("venue"))
            withAdditionalProperties(event)
        }
    }

    private fun parseDate(date: String) = LocalDateTime.parse(date, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).atVienna()

    private fun StructuredEventBuilder.withVenue(venue: JsonNode) {
        withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, venue.textOrNull("venue")?.let { Jsoup.parse(it).text() })
        withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, venue.textOrNull("city"))
        withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, venue.textOrNull("address"))
    }

    /**
     * returns the names of either the "categories" or "tags" of an event
     */
    protected fun getNames(
        event: JsonNode,
        taxonomy: String,
    ): List<String> = event.path(taxonomy).mapNotNull { it.textOrNull("name") }.map { Jsoup.parse(it).text() }

    /**
     * add or overwrite properties which are specific for the website
     */
    protected abstract fun StructuredEventBuilder.withAdditionalProperties(event: JsonNode)
}
