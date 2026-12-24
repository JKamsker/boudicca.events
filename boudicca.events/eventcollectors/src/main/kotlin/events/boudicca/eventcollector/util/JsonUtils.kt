package events.boudicca.eventcollector.util

import org.jsoup.nodes.Document
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

private val objectMapper = ObjectMapper()

fun parseJson(json: String): JsonNode = objectMapper.readTree(json)

/**
 * returns the value of the field as text, or null if it is missing, null, blank, or not a simple value.
 * a lot of apis return false instead of null for missing values, so false is also treated as missing
 */
fun JsonNode.textOrNull(fieldName: String): String? {
    val node = this.get(fieldName)?.takeIf { it.isValueNode && !it.isNull } ?: return null
    val isFalse = node.isBoolean && !node.asBoolean()
    return if (isFalse) null else node.asString().trim().ifEmpty { null }
}

/**
 * finds the first schema.org/Event which is embedded as json-ld in this document
 */
fun Document.findJsonLdEvent(): JsonNode? =
    this
        .select("script[type=application/ld+json]")
        .map { parseJson(it.data()) }
        .flatMap { if (it.isArray) it.toList() else listOf(it) }
        .firstOrNull { it.textOrNull("@type")?.endsWith("Event") == true }
