package base.boudicca.api.eventcollector

import assertk.assertThat
import assertk.assertions.containsExactly
import base.boudicca.Broken
import base.boudicca.api.eventcollector.collections.Collections
import base.boudicca.api.eventcollector.runner.NoopRunnerEnricher
import base.boudicca.api.eventcollector.runner.RunnerIngestionInterface
import base.boudicca.model.Event
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class BrokenEventCollectorTest {
    @Test
    fun shouldIgnoreBrokenCollectors() {
        val events = mutableListOf<Event>()

        EventCollectorCoordinatorBuilder()
            .addEventCollector(WorkingCollector())
            .addEventCollector(BrokenCollector())
            .setRunnerIngestionInterface(RunnerIngestionInterface { events.addAll(it) })
            .setRunnerEnricherInterface(NoopRunnerEnricher)
            .build()
            .getEventCollectionRunner()
            .run()

        assertThat(events.map { it.name }).containsExactly("working")
        assertThat(Collections.getLastFullCollection().singleCollections.map { it.collectorName }).containsExactly("working")
    }

    private class WorkingCollector : EventCollector {
        override fun getName(): String = "working"

        override fun collectEvents(): List<Event> = listOf(Event("working", OffsetDateTime.now()))
    }

    @Broken(reason = "test")
    private class BrokenCollector : EventCollector {
        override fun getName(): String = "broken"

        override fun collectEvents(): List<Event> = listOf(Event("broken", OffsetDateTime.now()))
    }
}
