package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.dsl.StructuredEventBuilder
import tools.jackson.databind.JsonNode

class FlexCollector : TheEventsCalendarCollector("flex", "https://flex.at") {
    override fun StructuredEventBuilder.withAdditionalProperties(event: JsonNode) {
        val isConcert = getNames(event, "categories").contains("Live")
        withProperty(SemanticKeys.TYPE_PROPERTY, if (isConcert) "concert" else "club")
        withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
        withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Flex")
        withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Flex")
        withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://flex.at/")
        withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Wien")
    }
}
