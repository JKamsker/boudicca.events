package events.boudicca.enricher.service

import base.boudicca.SemanticKeys
import base.boudicca.enricher.service.Enricher
import base.boudicca.model.structured.StructuredEvent
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Service

/**
 * sets the city if an event only has an address with an austrian postal code, like "Emotion Apotheke Einsteinstraße 3 4020 Linz".
 * some websites put the whole address into the name of the location, so also look there
 */
@Service
@Order(EnricherOrderConstants.CITY_ENRICHER_ORDER)
class CityEnricher : Enricher {
    // postal code, and then all following words until something which cannot be part of the name of a city. "Wien 2" should be only "Wien"
    private val cityRegex = Regex("(?:^|[\\s,;(-])[1-9]\\d{3}[ \\t]+(\\p{Lu}[\\p{L}./-]*(?:[ \\t]+[\\p{L}/][\\p{L}./-]*)*)")
    private val countryRegex = Regex("[ \\t]+(?:Österreich|Oesterreich|Austria|AT)$", RegexOption.IGNORE_CASE)
    private val streetRegex = Regex("(?:straße|strasse|gasse|platz)$", RegexOption.IGNORE_CASE)

    override fun enrich(event: StructuredEvent): StructuredEvent {
        if (event.getProperty(SemanticKeys.LOCATION_CITY_PROPERTY).any { it.second.isNotBlank() }) {
            return event
        }
        val city =
            listOf(SemanticKeys.LOCATION_ADDRESS_PROPERTY, SemanticKeys.LOCATION_NAME_PROPERTY)
                .flatMap { event.getProperty(it) }
                .firstNotNullOfOrNull { findCity(it.second) }
                ?: return event
        return event.toBuilder().withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, city).build()
    }

    // take the last one, since the first one could be a (very big) house number
    private fun findCity(address: String): String? =
        cityRegex
            .findAll(address)
            .map { it.groupValues[1].replace(countryRegex, "").trimEnd('.', '-', '/') }
            .lastOrNull { !streetRegex.containsMatchIn(it) }
}
