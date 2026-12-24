package events.boudicca.eventcollector

import base.boudicca.SemanticKeys
import base.boudicca.api.eventcollector.EventCollectionRunner
import base.boudicca.api.eventcollector.EventCollector
import base.boudicca.api.eventcollector.collections.Collections
import base.boudicca.api.eventcollector.collections.SingleCollection
import base.boudicca.api.eventcollector.runner.NoopRunnerEnricher
import base.boudicca.api.eventcollector.util.FetcherFactory
import base.boudicca.model.Event
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.system.exitProcess

private const val MAX_PRINTED_EVENTS = 5
private const val MAX_ERROR_RATE = 0.05

/**
 * runs the eventcollectors with the names (or class names) given as arguments (or all of them if there are none) against the real websites, without ingesting anything,
 * and fails if one of them collects no events or logs too many errors. also runs collectors which are marked as broken.
 *
 * use it via gradle: ./gradlew :boudicca.events:eventcollectors:checkCollectors --args="zuckerfabrik posthof"
 */
fun main(args: Array<String>) {
    enableDownloadOfMissingIntermediateCertificates()
    FetcherFactory.disableRetries = true // we want fast feedback

    val allCollectors = createEventCollectors()
    val unknownNames = args.filter { arg -> allCollectors.none { it.matches(arg) } }
    require(unknownNames.isEmpty()) { "unknown collectors: $unknownNames, available are: ${allCollectors.map { it.getName() }.sorted()}" }

    val collectors = if (args.isEmpty()) allCollectors else allCollectors.filter { args.any(it::matches) }
    val collectedEvents = ConcurrentLinkedQueue<Event>()
    EventCollectionRunner(collectors, { collectedEvents.addAll(it) }, NoopRunnerEnricher).run()

    val eventsByCollector = collectedEvents.groupBy { it.data[SemanticKeys.COLLECTORNAME] }
    val results = Collections.getLastFullCollection().singleCollections.sortedBy { it.collectorName }
    results.forEach { result ->
        println("==== ${result.collectorName}")
        eventsByCollector[result.collectorName]?.sortedBy { it.startDate }?.take(MAX_PRINTED_EVENTS)?.forEach { println(it) }
        result.logLines.forEach { println(it.toString().trim()) }
    }

    println("==== summary")
    results.forEach {
        val status = if (it.isOk()) "OK    " else "FAILED"
        println("$status ${it.collectorName}: ${it.totalEventsCollected} events, ${it.errorCount} errors, ${it.warningCount} warnings")
    }
    exitProcess(if (results.all { it.isOk() }) 0 else 1)
}

private fun EventCollector.matches(nameOrClass: String) = getName() == nameOrClass || javaClass.simpleName == nameOrClass

// a few errors are fine, since websites often have some dead links or broken events
private fun SingleCollection.isOk(): Boolean {
    val events = totalEventsCollected ?: 0
    return events > 0 && errorCount <= events * MAX_ERROR_RATE
}
