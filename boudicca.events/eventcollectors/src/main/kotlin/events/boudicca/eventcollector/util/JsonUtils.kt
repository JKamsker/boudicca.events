package events.boudicca.eventcollector.util

import io.github.oshai.kotlinlogging.KotlinLogging
import org.jsoup.nodes.Document
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

private val logger = KotlinLogging.logger {}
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
 * finds the first schema.org/Event which is embedded as json-ld in this document. scripts with invalid json are ignored
 */
fun Document.findJsonLdEvent(): JsonNode? =
    this
        .select("script[type=application/ld+json]")
        .asSequence()
        .mapNotNull { parseJsonOrNull(it.data()) }
        .flatMap { if (it.isArray) it.toList() else listOf(it) }
        .flatMap { listOf(it) + it.path("@graph").toList() }
        .firstOrNull { isEvent(it) }

private fun parseJsonOrNull(json: String): JsonNode? =
    try {
        parseJson(json)
    } catch (e: JacksonException) {
        logger.warn(e) { "ignoring invalid json-ld" }
        null
    }

// the type can be a single value or a list
private fun isEvent(node: JsonNode): Boolean {
    val type = node.path("@type")
    return (if (type.isArray) type.toList() else listOf(type)).any { it.isString && it.asString().endsWith("Event") }
}
