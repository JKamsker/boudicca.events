package base.boudicca.ai

import com.fasterxml.jackson.databind.ObjectMapper
import java.net.HttpURLConnection
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * client for the "chat completions" api, which is supported by nearly all providers and also by local servers like ollama
 */
class OpenAiCompatibleLlmClient(
    private val configuration: AiConfiguration,
    private val httpClient: HttpClient = HttpClient.newHttpClient(),
) : LlmClient {
    private val objectMapper = ObjectMapper()

    override fun complete(
        instructions: String,
        input: String,
    ): LlmResponse {
        val body =
            mapOf(
                "model" to configuration.model,
                "messages" to
                    listOf(
                        mapOf("role" to "system", "content" to instructions),
                        mapOf("role" to "user", "content" to input),
                    ),
            )
        val requestBuilder =
            HttpRequest
                .newBuilder(URI.create(configuration.endpoint.removeSuffix("/") + "/chat/completions"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
        if (configuration.apiKey != null) {
            requestBuilder.header("Authorization", "Bearer ${configuration.apiKey}")
        }

        val response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != HttpURLConnection.HTTP_OK) {
            throw AiException("request to ai provider ${configuration.provider} failed with status code ${response.statusCode()}")
        }
        return parseResponse(response.body())
    }

    private fun parseResponse(body: String): LlmResponse {
        val json = objectMapper.readTree(body)
        val choice = json.path("choices").path(0)
        val finishReason = choice.path("finish_reason").asText()
        val content = choice.path("message").path("content")
        if (finishReason == "length" || !content.isTextual) {
            throw AiException("ai provider ${configuration.provider} did not return a complete answer, finish reason was '$finishReason'")
        }
        val usage = json.path("usage")
        return LlmResponse(content.asText(), usage.path("prompt_tokens").asLong(), usage.path("completion_tokens").asLong())
    }

    companion object {
        private val TIMEOUT = Duration.ofMinutes(2)
    }
}
