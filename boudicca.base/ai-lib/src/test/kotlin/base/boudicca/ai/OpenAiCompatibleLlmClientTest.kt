package base.boudicca.ai

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress

class OpenAiCompatibleLlmClientTest {
    private lateinit var server: HttpServer
    private var statusCode = 200
    private var response = ""
    private var requestBody = ""
    private var authorization: String? = null

    @BeforeEach
    fun startServer() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/v1/chat/completions") { exchange ->
            requestBody = String(exchange.requestBody.readAllBytes())
            authorization = exchange.requestHeaders.getFirst("Authorization")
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
    fun shouldFailOnTruncatedAnswer() {
        response = """{"choices":[{"finish_reason":"length","message":{"content":"ans"}}]}"""
        assertFailure { createClient().complete("instructions", "input") }.isInstanceOf(AiException::class)
    }

    private fun createClient() = OpenAiCompatibleLlmClient(AiConfiguration("http://${server.address.hostString}:${server.address.port}/v1/", "model", "provider", "key"))
}
