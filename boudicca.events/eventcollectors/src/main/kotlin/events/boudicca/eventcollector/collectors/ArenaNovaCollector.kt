package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.model.structured.dsl.StructuredEventBuilder
import tools.jackson.databind.JsonNode

class ArenaNovaCollector : TheEventsCalendarCollector("arenanova", "https://arenanova.com") {
    override fun StructuredEventBuilder.withAdditionalProperties(event: JsonNode) {
        withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Arena Nova")
        withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Arena Nova")
        withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://arenanova.com/")
        withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wiener Neustadt")
    }
}
