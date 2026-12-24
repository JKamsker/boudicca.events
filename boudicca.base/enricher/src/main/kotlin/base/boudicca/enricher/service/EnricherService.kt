package base.boudicca.enricher.service

import base.boudicca.api.enricher.model.EnrichRequestDTO
import base.boudicca.getBrokenAnnotation
import base.boudicca.model.Event
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service

@Service
class EnricherService(
    enrichers: List<Enricher>,
    private val eventPublisher: ApplicationEventPublisher,
) {
    private val logger = KotlinLogging.logger {}
    private val enrichers = enrichers.filter { !isBroken(it) }

    fun enrich(enrichRequestDTO: EnrichRequestDTO): List<Event> {
        var enrichedEvents = enrichRequestDTO.events?.map { it.toStructuredEvent() } ?: emptyList()
        for (enricher in enrichers) {
            enrichedEvents = enricher.enrich(enrichedEvents)
        }
        return enrichedEvents.map { it.toFlatEvent() }
    }

    fun forceUpdate() {
        eventPublisher.publishEvent(ForceUpdateEvent())
    }

    private fun isBroken(enricher: Enricher): Boolean {
        val broken = enricher.getBrokenAnnotation() ?: return false
        logger.warn { "ignoring enricher ${enricher.javaClass.simpleName} because it is marked as broken: ${broken.reason}" }
        return true
    }
}

class ForceUpdateEvent
