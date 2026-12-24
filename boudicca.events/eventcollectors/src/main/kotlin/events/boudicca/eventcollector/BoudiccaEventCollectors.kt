package events.boudicca.eventcollector

import base.boudicca.api.eventcollector.Configuration
import base.boudicca.api.eventcollector.EventCollectorCoordinatorBuilder
import base.boudicca.springboot.common.OpenTelemetryUtils
import io.opentelemetry.api.GlobalOpenTelemetry

fun main() {
    enableDownloadOfMissingIntermediateCertificates()
    val otel =
        OpenTelemetryUtils.createOpenTelemetry(
            Configuration.getProperty("boudicca.monitoring.endpoint"),
            Configuration.getProperty("boudicca.monitoring.user"),
            Configuration.getProperty("boudicca.monitoring.password"),
            "collectors",
        )
    GlobalOpenTelemetry.set(otel)

    val eventCollectorCoordinator =
        EventCollectorCoordinatorBuilder(otel)
            .captureHttpCalls()
            .addEventCollectors(createEventCollectors())
            .build()

    eventCollectorCoordinator.startWebUi()
    eventCollectorCoordinator.run()
}
