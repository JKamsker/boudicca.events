package events.boudicca.eventcollector.util

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.jsoup.Jsoup
import org.junit.jupiter.api.Test

class JsonUtilsTest {
    @Test
    fun shouldTreatEverythingWithoutValueAsNull() {
        val json = parseJson("""{"text":" a ","number":5,"null":null,"false":false,"blank":" ","list":[],"object":{}}""")
        assertThat(json.textOrNull("text")).isEqualTo("a")
        assertThat(json.textOrNull("number")).isEqualTo("5")
        for (field in listOf("null", "false", "blank", "list", "object", "missing")) {
            assertThat(json.textOrNull(field)).isNull()
        }
    }

    @Test
    fun shouldFindJsonLdEvent() {
        val script = { json: String -> """<script type="application/ld+json">$json</script>""" }
        val html = script("""{"@type":"Organization"}""") + script("""[{"@type":"WebPage"},{"@type":"MusicEvent","name":"foo"}]""")
        assertThat(Jsoup.parse(html).findJsonLdEvent()?.textOrNull("name")).isEqualTo("foo")
        val graph = script("{invalid") + script("""{"@graph":[{"@type":"WebPage"},{"@type":["Thing","Event"],"name":"bar"}]}""")
        assertThat(Jsoup.parse(graph).findJsonLdEvent()?.textOrNull("name")).isEqualTo("bar")
        assertThat(Jsoup.parse("<p>nothing</p>").findJsonLdEvent()).isNull()
    }
}
