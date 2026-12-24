package base.boudicca.ai

/**
 * sends one prompt to a large language model. implementations have to be thread-safe!
 */
fun interface LlmClient {
    /**
     * @param instructions what the model should do, never put data from websites in here
     * @param input the data the model should work on
     */
    fun complete(
        instructions: String,
        input: String,
    ): LlmResponse
}

data class LlmResponse(
    val text: String,
    val inputTokens: Long,
    val outputTokens: Long,
)

class AiException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
