package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.TwoStepEventCollector
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import events.boudicca.eventcollector.util.VIENNA_ZONE
import events.boudicca.eventcollector.util.atVienna
import events.boudicca.eventcollector.util.parseJson
import events.boudicca.eventcollector.util.textOrNull
import org.jsoup.Jsoup
import tools.jackson.databind.JsonNode
import java.time.LocalDate
import java.time.OffsetDateTime

class CoderDojoLinzCollector : TwoStepEventCollector<JsonNode>("coderdojolinz") {
    private val fetcher = FetcherFactory.newFetcher()
    private val apiUrl = "https://cdw-planner.azurewebsites.net/api/events?past=false"
    private val websiteUrl = "https://linz.coderdojo.net/termine"

    override fun getAllUnparsedEvents(): List<JsonNode> = parseJson(fetcher.fetchUrl(apiUrl)).toList()

    override fun parseStructuredEvent(event: JsonNode): StructuredEvent {
        val type = event.textOrNull("type")!!
        // looks like "<a>Grand Garage</a>, 2. Stock, <a>Peter-Behrens-Platz 6, 4020 Linz</a>"
        val location = Jsoup.parse(event.textOrNull("location") ?: "")
        val address = location.select("a").firstOrNull { it.text().contains(Regex("\\d{4} \\p{L}+")) }?.text()
        val (startDate, endDate) = parseDates(event, type, location.text())
        val workshops = event.path("workshops").mapNotNull { it.textOrNull("title") }

        return structuredEvent("$type Linz", startDate) {
            withProperty(SemanticKeys.ENDDATE_PROPERTY, endDate)
            withProperty(SemanticKeys.URL_PROPERTY, websiteUrl)
            withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(websiteUrl, apiUrl))
            withProperty(SemanticKeys.TYPE_PROPERTY, "workshop")
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.TECH)
            withProperty(SemanticKeys.DESCRIPTION_TEXT_PROPERTY, workshops.joinToString("\n") { "* $it" })
            withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, location.text().substringBefore(","))
            withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, address)
            withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, address?.replace(Regex(".*\\d{4} "), ""))
        }
    }

    /**
     * the api only contains the time as part of the workshops, which are added shortly before the event.
     * the website uses the same default times as we do here if there are no workshops
     */
    private fun parseDates(
        event: JsonNode,
        type: String,
        location: String,
    ): Pair<OffsetDateTime, OffsetDateTime> {
        val workshopStart = event.path("workshops").mapNotNull { it.textOrNull("begintime") }.minOrNull()
        val workshopEnd = event.path("workshops").mapNotNull { it.textOrNull("endtime") }.maxOrNull()
        if (workshopStart != null && workshopEnd != null) {
            return Pair(parseDate(workshopStart), parseDate(workshopEnd))
        }
        val (startHour, endHour) =
            when {
                type != "CoderDojo" -> Pair(15, 19)
                location.contains("Leonding") || location.contains("Lentos") -> Pair(15, 17)
                else -> Pair(16, 18)
            }
        val date = LocalDate.parse(event.textOrNull("date")!!.substringBefore("T"))
        return Pair(date.atTime(startHour, 0).atVienna(), date.atTime(endHour, 0).atVienna())
    }

    private fun parseDate(date: String): OffsetDateTime = OffsetDateTime.parse(date).atZoneSameInstant(VIENNA_ZONE).toOffsetDateTime()
}
