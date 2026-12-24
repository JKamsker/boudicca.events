package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.collectors.IcalCollector
import base.boudicca.api.eventcollector.collectors.util.IcalParser
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.structuredEvent
import biweekly.component.VEvent
import events.boudicca.eventcollector.util.findTimeRange
import events.boudicca.eventcollector.util.isUpcoming
import events.boudicca.eventcollector.util.toDatePair
import events.boudicca.eventcollector.util.withDescription
import org.jsoup.Jsoup
import java.time.LocalDate
import java.util.Optional

class ValentinumCollector : IcalCollector("valentinum") {
    private val fetcher = FetcherFactory.newFetcher()
    private val url = "https://www.valentinum.at/index.php?option=com_dpcalendar&task=ical.download&id=12"

    override fun getAllIcalResources(): List<String> = listOf(fetcher.fetchUrl(url))

    override fun mapVEventToEvent(vEvent: VEvent): Optional<StructuredEvent> =
        IcalParser
            .mapVEventToEvent(vEvent)
            .map { fixDate(vEvent, it) }
            .filter { isUpcoming(it.startDate, it.getProperty(SemanticKeys.ENDDATE_PROPERTY).firstOrNull()?.second) }
            .map { addProperties(vEvent, it) }

    /**
     * most events are saved as all-day events, and have the real time in the second line of the description
     */
    private fun fixDate(
        vEvent: VEvent,
        event: StructuredEvent,
    ): StructuredEvent {
        val start = vEvent.dateStart.value
        if (start.hasTime()) {
            return event
        }
        val date = LocalDate.of(start.rawComponents.year, start.rawComponents.month, start.rawComponents.date)
        val dates = toDatePair(date, findTimeRange(vEvent.description?.value ?: ""))
        return structuredEvent(event.name, dates.startDate) {
            withProperty(SemanticKeys.ENDDATE_PROPERTY, dates.endDate)
            withProperty(SemanticKeys.URL_PROPERTY, vEvent.url?.value)
        }
    }

    private fun addProperties(
        vEvent: VEvent,
        event: StructuredEvent,
    ): StructuredEvent {
        val description = vEvent.getExperimentalProperty("X-ALT-DESC")?.value ?: ""
        return event
            .toBuilder()
            .apply {
                withDescription(Jsoup.parse(description).body())
                withProperty(
                    SemanticKeys.TYPE_PROPERTY,
                    vEvent.description
                        ?.value
                        ?.lines()
                        ?.first()
                        ?.substringBefore(" - ")
                        ?.trim(),
                )
                withProperty(SemanticKeys.PICTURE_URL_PROPERTY, vEvent.getExperimentalProperty("X-IMAGE-FULL")?.value)
                withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Valentinum")
                withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Valentinum")
                withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.valentinum.at/")
                withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "St. Valentin")
                withProperty(SemanticKeys.SOURCES_PROPERTY, listOf(url))
            }.build()
    }
}
