package base.boudicca.ai

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import base.boudicca.fetcher.InMemoryFetcherCache
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.OffsetDateTime

class AiServiceTest {
    private val configuration = AiConfiguration("http://localhost", "llama3.1:8b", "ollama", apiKey = "secret")
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun shouldParseDatesEvenIfModelAddsExplanations() {
        val answer = """Sure! ```json [{"start":"2027-03-01T19:00","end":null},{"start":"2027-07-08T19:00","end":"2027-07-08T22:30"}]```"""

        val dates = createService(answer).parseDates("some text", "test", today)

        assertThat(dates).containsExactly(
            AiDatePair(OffsetDateTime.parse("2027-03-01T19:00+01:00"), null),
            AiDatePair(OffsetDateTime.parse("2027-07-08T19:00+02:00"), OffsetDateTime.parse("2027-07-08T22:30+02:00")),
        )
    }

    @Test
    fun shouldReturnEmptyListForNoDates() {
        assertThat(createService("[]").parseDates("some text", "test", today)).isEmpty()
    }

    @Test
    fun shouldFailOnGarbage() {
        for (answer in listOf("I do not know", """[{"end":"2027-07-08T22:30"}]""", """[{"start":"tomorrow"}]""", "][")) {
            assertFailure { createService(answer).parseDates("some text", "test", today) }.isInstanceOf(AiException::class)
        }
    }

    @Test
    fun shouldNeverPutInputIntoInstructions() {
        val service =
            AiService(configuration, { instructions, input ->
                assertThat(input).isEqualTo("the input")
                assertThat(instructions.contains("the input")).isEqualTo(false)
                assertThat(instructions.contains("2026-12-24")).isEqualTo(true)
                LlmResponse("[]", 1, 1)
            })
        service.parseDates("the input", "test", today)
    }

    @Test
    fun shouldTrackUsageByCallerAndUseCache() {
        var calls = 0
        val service =
            AiService(
                configuration,
                { _, _ ->
                    calls++
                    LlmResponse("[]", 10, 5)
                },
                InMemoryFetcherCache(),
            )

        service.parseDates("a", "collector1", today)
        service.parseDates("a", "collector1", today)
        service.parseDates("b", "collector1", today)
        service.parseDates("c", "collector2", today)

        assertThat(calls).isEqualTo(3)
        assertThat(service.getTokenUsage()).isEqualTo(mapOf("collector1" to TokenUsage(20, 10), "collector2" to TokenUsage(10, 5)))
    }

    @Test
    fun shouldNotCacheInvalidAnswersButCountTheirTokens() {
        val responses =
            mutableListOf(LlmResponse("garbage", 1, 1), LlmResponse("[]", 1, 1, isComplete = false), LlmResponse("[]", 1, 1))
        val service = AiService(configuration, { _, _ -> responses.removeFirst() }, InMemoryFetcherCache())

        assertFailure { service.parseDates("a", "test", today) }.isInstanceOf(AiException::class)
        assertFailure { service.parseDates("a", "test", today) }.isInstanceOf(AiException::class)
        assertThat(service.parseDates("a", "test", today)).isEmpty()
        assertThat(service.getTokenUsage()).isEqualTo(mapOf("test" to TokenUsage(3, 3)))
    }

    @Test
    fun shouldCreateValidVariants() {
        assertThat(createService("[]").variants.map { it.toKeyString() }).containsExactly("aiprovider=ollama", "aitype=llm", "aimodel=llama3.1-8b")
    }

    @Test
    fun shouldNotLeakApiKey() {
        assertThat(configuration.toString().contains("secret")).isEqualTo(false)
    }

    @Test
    fun shouldBeDisabledWithoutConfiguration() {
        assertThat(AiService.create { null }).isNull()
    }

    private fun createService(answer: String) = AiService(configuration, { _, _ -> LlmResponse(answer, 1, 1) })
}
