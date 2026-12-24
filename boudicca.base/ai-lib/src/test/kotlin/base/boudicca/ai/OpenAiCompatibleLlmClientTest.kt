package base.boudicca.ai

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import base.boudicca.fetcher.HostRegistry
import base.boudicca.fetcher.RequestExecutor
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration

class OpenAiCompatibleLlmClientTest {
    private lateinit var server: HttpServer
    private var statusCode = 200
    private var response = ""
    private var requestBody = ""
    private var authorization: String? = null
    private var retryAfter: String? = null
    private val sleeps = mutableListOf<Long>()

    @BeforeEach
    fun startServer() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/v1/chat/completions") { exchange ->
            requestBody = String(exchange.requestBody.readAllBytes())
            authorization = exchange.requestHeaders.getFirst("Authorization")
            retryAfter?.let { exchange.responseHeaders.add("Retry-After", it) }
            val bytes = response.toByteArray()
            exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @AfterEach
    fun stopServer() {
        server.stop(0)
    }

    @Test
    fun shouldSendRequestAndParseResponse() {
        response = """{"choices":[{"finish_reason":"stop","message":{"content":"answer"}}],"usage":{"prompt_tokens":7,"completion_tokens":3}}"""

        val result = createClient().complete("instructions", "input with \"quotes\"")

        assertThat(result).isEqualTo(LlmResponse("answer", 7, 3))
        assertThat(authorization).isEqualTo("Bearer key")
        assertThat(requestBody).contains("""{"role":"system","content":"instructions"}""")
        assertThat(requestBody).contains("""{"role":"user","content":"input with \"quotes\""}""")
    }

    @Test
    fun shouldFailOnErrorStatus() {
        statusCode = 401
        assertFailure { createClient().complete("instructions", "input") }.isInstanceOf(AiException::class)
    }

    @Test
    fun shouldMarkTruncatedAnswerAsIncomplete() {
        response = """{"choices":[{"finish_reason":"length","message":{"content":"ans"}}],"usage":{"prompt_tokens":7,"completion_tokens":3}}"""
        assertThat(createClient().complete("instructions", "input")).isEqualTo(LlmResponse("ans", 7, 3, isComplete = false))
    }

    @Test
    fun shouldFailOnInvalidJson() {
        response = "<html>"
        assertFailure { createClient().complete("instructions", "input") }.isInstanceOf(AiException::class)
    }

    @Test
    fun shouldFailIfServerIsNotReachable() {
        val client = createClient()
        server.stop(0)
        assertFailure { client.complete("instructions", "input") }.isInstanceOf(AiException::class)
    }

    @Test
    fun shouldTimeOutIfBodyNeverArrives() {
        server.createContext("/slow/chat/completions") { it.sendResponseHeaders(200, 100) } // headers only, but no body
        val client = OpenAiCompatibleLlmClient(createConfiguration("slow"), timeout = Duration.ofMillis(300), requestExecutor = createRequestExecutor(1))
        assertFailure { client.complete("instructions", "input") }.isInstanceOf(AiException::class)
    }

    @Test
    fun shouldRetryIfProviderIsOverloaded() {
        statusCode = 429
        retryAfter = "100"
        assertFailure { createClient(maxAttempts = 3).complete("instructions", "input") }.isInstanceOf(AiException::class)
        assertThat(sleeps).isEqualTo(listOf(100_000L, 120_000L))
    }

    private fun createClient(maxAttempts: Int = 1) = OpenAiCompatibleLlmClient(createConfiguration("v1/"), requestExecutor = createRequestExecutor(maxAttempts))

    private fun createRequestExecutor(maxAttempts: Int) = RequestExecutor(maxAttempts = maxAttempts, hostRegistry = HostRegistry(), sleeper = { sleeps.add(it) }, random = { 0.0 })

    private fun createConfiguration(path: String) = AiConfiguration("http://${server.address.hostString}:${server.address.port}/$path", "model", "provider", "key")
}
