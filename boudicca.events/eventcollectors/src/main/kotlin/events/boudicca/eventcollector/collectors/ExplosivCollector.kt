package events.boudicca.eventcollector.collectors

import base.boudicca.SemanticKeys
import base.boudicca.model.EventCategory
import base.boudicca.model.structured.dsl.StructuredEventBuilder
import tools.jackson.databind.JsonNode

class ExplosivCollector : TheEventsCalendarCollector("explosiv", "https://www.explosiv.at") {
    private val nonGenreCategories = setOf("Events", "Eigenveranstaltung", "Special", "Open Stage")

    override fun StructuredEventBuilder.withAdditionalProperties(event: JsonNode) {
        val genres = getNames(event, "categories").filter { !nonGenreCategories.contains(it) }
        if (genres.isNotEmpty()) {
            withProperty(SemanticKeys.TYPE_PROPERTY, "concert")
            withProperty(SemanticKeys.CATEGORY_PROPERTY, EventCategory.MUSIC)
            withProperty(SemanticKeys.CONCERT_GENRE_PROPERTY, genres.joinToString(", "))
        }
        withProperty(SemanticKeys.PICTURE_COPYRIGHT_PROPERTY, "Explosiv")
        withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, "Explosiv")
        withProperty(SemanticKeys.LOCATION_URL_PROPERTY, "https://www.explosiv.at/")
        withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, "Graz")
    }
}
