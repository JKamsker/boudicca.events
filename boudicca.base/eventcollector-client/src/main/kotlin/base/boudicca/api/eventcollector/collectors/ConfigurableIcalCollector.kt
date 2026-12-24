package base.boudicca.api.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.collectors.util.IcalParser
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.fetcher.Fetcher
import base.boudicca.model.structured.StructuredEvent
import base.boudicca.model.structured.dsl.StructuredEventBuilder
import biweekly.component.VEvent
import java.util.Optional

/**
 * EventCollector which collects all events from one or multiple ical urls and can be used without subclassing it, for example:
 * ```
 * ConfigurableIcalCollector(
 *     name = "mycollector",
 *     icalUrls = listOf("https://example.com/events.ics"),
 *     additionalProperties = { vEvent ->
 *         withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Linz")
 *         withProperty(SemanticKeys.TAGS_PROPERTY, vEvent.categories.flatMap { it.values })
 *     },
 * )
 * ```
 * @param name name of the collector
 * @param icalUrls the urls of the .ics files to collect
 * @param eventMapper maps a VEvent to an Event, or to an empty Optional if the VEvent should be ignored.
 *  the default maps all common properties, see [IcalParser.mapVEventToEvent]
 * @param additionalProperties callback for adding or overwriting properties, will be called after the [eventMapper]
 * @param fetcher fetcher to use for the [icalUrls]
 */
class ConfigurableIcalCollector(
    name: String,
    private val icalUrls: List<String>,
    private val eventMapper: (VEvent) -> Optional<StructuredEvent> = IcalParser::mapVEventToEvent,
    private val additionalProperties: StructuredEventBuilder.(VEvent) -> Unit = {},
    private val fetcher: Fetcher = FetcherFactory.newFetcher(),
) : IcalCollector(name) {
    override fun getAllIcalResources(): List<String> = icalUrls.map { fetcher.fetchUrl(it) }

    override fun mapVEventToEvent(vEvent: VEvent): Optional<StructuredEvent> =
        eventMapper(vEvent).map { event ->
            event
                .toBuilder()
                .apply {
                    withProperty(SemanticKeys.SOURCES_PROPERTY, icalUrls)
                    additionalProperties(vEvent)
                }.build()
        }
}
