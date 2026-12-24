package base.boudicca.ai

import base.boudicca.fetcher.FetcherException
import base.boudicca.fetcher.RequestExecutor
import base.boudicca.fetcher.parseRetryAfter
import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.ObjectMapper
import java.net.HttpURLConnection
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.jvm.optionals.getOrNull

/**
 * client for the "chat completions" api, which is supported by nearly all providers and also by local servers like ollama
 */
class OpenAiCompatibleLlmClient(
    private val configuration: AiConfiguration,
    private val httpClient: HttpClient = HttpClient.newHttpClient(),
    private val timeout: Duration = DEFAULT_TIMEOUT,
    // no additional delay for slow answers, since those are normal for a llm
    private val requestExecutor: RequestExecutor = RequestExecutor(delayFactor = 0.0, maxAttempts = MAX_ATTEMPTS),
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
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
        if (configuration.apiKey != null) {
            requestBuilder.header("Authorization", "Bearer ${configuration.apiKey}")
        }

        val request = requestBuilder.build()
        val response =
            try {
                requestExecutor.execute(configuration.endpoint) { send(request) }
            } catch (e: Exception) {
                if (e is InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                throw AiException("request to ai provider ${configuration.provider} failed: ${e.message}", e)
            }
        return parseResponse(response.body())
    }

    // the timeout of the HttpRequest ends when the headers arrive, but we also want to have one for the body
    private fun send(request: HttpRequest): HttpResponse<String> {
        val future = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
        val response =
            try {
                future.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
            } finally {
                future.cancel(true) // does nothing if it is already finished
            }
        if (response.statusCode() != HttpURLConnection.HTTP_OK) {
            throw FetcherException(
                "status code ${response.statusCode()}",
                response.statusCode(),
                parseRetryAfter(response.headers().firstValue("Retry-After").getOrNull()),
            )
        }
        return response
    }

    private fun parseResponse(body: String): LlmResponse {
        val json =
            try {
                objectMapper.readTree(body)
            } catch (e: JsonProcessingException) {
                throw AiException("ai provider ${configuration.provider} returned invalid json", e)
            }
        val choice = json.path("choices").path(0)
        val content = choice.path("message").path("content")
        val usage = json.path("usage")
        return LlmResponse(
            text = content.asText(),
            inputTokens = usage.path("prompt_tokens").asLong(),
            outputTokens = usage.path("completion_tokens").asLong(),
            isComplete = content.isTextual && choice.path("finish_reason").asText() != "length",
        )
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
        private val DEFAULT_TIMEOUT = Duration.ofMinutes(2)
    }
}
