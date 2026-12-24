package base.boudicca.enricher.service

import base.boudicca.Broken
import base.boudicca.api.enricher.model.EnrichRequestDTO
import base.boudicca.model.Event
import base.boudicca.model.structured.StructuredEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class EnricherServiceTest {
    @Test
    fun shouldIgnoreBrokenEnrichers() {
        val service = EnricherService(listOf(WorkingEnricher(), BrokenEnricher())) { }

        val events = service.enrich(EnrichRequestDTO(listOf(Event("event", OffsetDateTime.now()))))

        assertEquals(listOf("event enriched"), events.map { it.name })
    }

    private class WorkingEnricher : Enricher {
        override fun enrich(event: StructuredEvent): StructuredEvent = event.copy(name = event.name + " enriched")
    }

    @Broken(reason = "test")
    private class BrokenEnricher : Enricher {
        override fun enrich(event: StructuredEvent): StructuredEvent = error("should not be called")
    }
}
