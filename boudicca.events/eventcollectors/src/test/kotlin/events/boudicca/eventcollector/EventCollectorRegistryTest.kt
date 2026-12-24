package events.boudicca.eventcollector

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import base.boudicca.getBrokenAnnotation
import org.junit.jupiter.api.Test
import java.io.File
import java.lang.reflect.Modifier
import java.time.LocalDate

class EventCollectorRegistryTest {
    private val collectors = createEventCollectors()

    @Test
    fun allCollectorsShouldHaveUniqueNames() {
        assertThat(collectors.map { it.getName() }.distinct().size).isEqualTo(collectors.size)
    }

    @Test
    fun allCollectorsShouldBeRegistered() {
        val classes =
            File("src/main/kotlin/events/boudicca/eventcollector/collectors")
                .listFiles()!!
                .map { Class.forName("events.boudicca.eventcollector.collectors." + it.nameWithoutExtension) }
                .filter { !Modifier.isAbstract(it.modifiers) }
        assertThat(collectors.map { it.javaClass.name }).containsExactlyInAnyOrder(*classes.map { it.name }.toTypedArray())
    }

    @Test
    fun brokenAnnotationsShouldBeUseful() {
        for (broken in collectors.mapNotNull { it.getBrokenAnnotation() }) {
            assertThat(broken.reason.isNotBlank()).isEqualTo(true)
            if (broken.since.isNotEmpty()) {
                LocalDate.parse(broken.since)
            }
        }
    }
}
