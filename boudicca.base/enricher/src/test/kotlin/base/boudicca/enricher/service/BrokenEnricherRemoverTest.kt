package base.boudicca.enricher.service

import base.boudicca.Broken
import base.boudicca.api.enricher.model.EnrichRequestDTO
import base.boudicca.model.Event
import base.boudicca.model.structured.StructuredEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.event.EventListener
import java.time.OffsetDateTime

class BrokenEnricherRemoverTest {
    @Test
    fun shouldIgnoreBrokenEnrichersAndTheirCallbacks() {
        AnnotationConfigApplicationContext(
            BrokenEnricherRemover::class.java,
            EnricherService::class.java,
            WorkingEnricher::class.java,
            BrokenEnricher::class.java,
            TestConfiguration::class.java,
        ).use { context ->
            val service = context.getBean(EnricherService::class.java)

            service.forceUpdate() // would fail if the event listener of the BrokenEnricher is called
            val events = service.enrich(EnrichRequestDTO(listOf(Event("event", OffsetDateTime.now()))))

            assertEquals(listOf("event enriched"), events.map { it.name })
            assertEquals(listOf(WorkingEnricher::class), context.getBeansOfType(Enricher::class.java).values.map { it::class })
        }
    }

    open class WorkingEnricher : Enricher {
        override fun enrich(event: StructuredEvent): StructuredEvent = event.copy(name = event.name + " enriched")
    }

    @Broken(reason = "test")
    open class BrokenEnricher : Enricher {
        override fun enrich(event: StructuredEvent): StructuredEvent = error("should not be called")

        @EventListener
        open fun onUpdate(ignored: ForceUpdateEvent): Unit = error("should not be called")
    }

    @Configuration
    open class TestConfiguration {
        @Bean
        open fun brokenEnricherFromBeanMethod() = BrokenEnricher()
    }
}
