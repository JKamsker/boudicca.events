package base.boudicca.api.eventcollector

import base.boudicca.Broken
import base.boudicca.api.eventcollector.runner.RunnerEnricherInterface
import base.boudicca.api.eventcollector.runner.RunnerIngestionInterface
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.getBrokenAnnotation
import io.github.oshai.kotlinlogging.KotlinLogging
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import java.time.Duration

/**
 * builds an EventCollectorCoordinator. eventcollectors annotated with [Broken] will be ignored
 */
class EventCollectorCoordinatorBuilder(
    private val otel: OpenTelemetry = GlobalOpenTelemetry.get(),
) {
    private val logger = KotlinLogging.logger {}

    init {
        FetcherFactory.otel = otel
    }

    private val eventCollectors: MutableList<EventCollector> = mutableListOf()
    private var interval: Duration = Duration.ofDays(1)
    private var runnerIngestionInterface: RunnerIngestionInterface? = null
    private var runnerEnricherInterface: RunnerEnricherInterface? = null
    private var captureHttpCalls: Boolean = false

    fun addEventCollector(eventCollector: EventCollector): EventCollectorCoordinatorBuilder {
        eventCollectors.add(eventCollector)
        return this
    }

    fun addEventCollectors(eventCollectors: Collection<EventCollector>): EventCollectorCoordinatorBuilder {
        this.eventCollectors.addAll(eventCollectors)
        return this
    }

    fun setCollectionInterval(interval: Duration): EventCollectorCoordinatorBuilder {
        this.interval = interval
        return this
    }

    fun setRunnerIngestionInterface(runnerIngestionInterface: RunnerIngestionInterface): EventCollectorCoordinatorBuilder {
        this.runnerIngestionInterface = runnerIngestionInterface
        return this
    }

    fun setRunnerEnricherInterface(runnerEnricherInterface: RunnerEnricherInterface): EventCollectorCoordinatorBuilder {
        this.runnerEnricherInterface = runnerEnricherInterface
        return this
    }

    fun captureHttpCalls(): EventCollectorCoordinatorBuilder {
        this.captureHttpCalls = true
        return this
    }

    fun build(): EventCollectorCoordinator {
        val finalEventCollectors = eventCollectors.filter { !isBroken(it) }
        return EventCollectorCoordinator(
            interval,
            finalEventCollectors,
            EventCollectionRunner(
                finalEventCollectors,
                runnerIngestionInterface ?: RunnerIngestionInterface.createFromConfiguration(otel),
                runnerEnricherInterface ?: RunnerEnricherInterface.createFromConfiguration(otel),
                otel,
                captureHttpCalls,
            ),
            otel,
        )
    }

    private fun isBroken(eventCollector: EventCollector): Boolean {
        val broken = eventCollector.getBrokenAnnotation() ?: return false
        logger.warn { "ignoring eventcollector ${eventCollector.getName()} because it is marked as broken: ${broken.reason}" }
        return true
    }
}
