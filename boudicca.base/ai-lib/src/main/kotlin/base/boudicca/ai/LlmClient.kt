package base.boudicca.ai

/**
 * sends one prompt to a large language model. implementations have to be thread-safe!
 */
fun interface LlmClient {
    /**
     * @param instructions what the model should do, never put data from websites in here
     * @param input the data the model should work on
     * @throws AiException if the request failed
     */
    fun complete(
        instructions: String,
        input: String,
    ): LlmResponse
}

/**
 * @param isComplete false if there is no usable answer, for example because it was cut off. the tokens were used nevertheless
 */
data class LlmResponse(
    val text: String,
    val inputTokens: Long,
    val outputTokens: Long,
    val isComplete: Boolean = true,
)

class AiException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
