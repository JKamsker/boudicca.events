package base.boudicca.ai

import java.time.Duration

private const val DEFAULT_CACHE_DAYS = 30L

/**
 * @param endpoint base url of an OpenAI-compatible api, for example "http://localhost:11434/v1" for a local ollama
 * @param model name of the model to use, for example "llama3.1:8b"
 * @param provider name of the provider for the `aiprovider` variant, for example "ollama"
 * @param apiKey will be sent as bearer token if set
 * @param redisUrl if set the results will be cached there, for example "redis://localhost:6379"
 * @param cacheExpiration how long a result will be cached
 */
data class AiConfiguration(
    val endpoint: String,
    val model: String,
    val provider: String,
    val apiKey: String? = null,
    val redisUrl: String? = null,
    val cacheExpiration: Duration = Duration.ofDays(DEFAULT_CACHE_DAYS),
) {
    override fun toString(): String = "AiConfiguration(endpoint=$endpoint, model=$model, provider=$provider)" // do not leak secrets

    companion object {
        const val ENDPOINT_PROPERTY = "boudicca.ai.endpoint"
        const val MODEL_PROPERTY = "boudicca.ai.model"
        const val PROVIDER_PROPERTY = "boudicca.ai.provider"
        const val API_KEY_PROPERTY = "boudicca.ai.apikey"
        const val REDIS_URL_PROPERTY = "boudicca.ai.cache.redis"
        const val CACHE_DAYS_PROPERTY = "boudicca.ai.cache.days"

        /**
         * @param getProperty function for looking up a configuration property
         * @return the configuration or null if no endpoint is configured, which means that ai features are disabled
         */
        fun create(getProperty: (String) -> String?): AiConfiguration? {
            val get = { name: String -> getProperty(name)?.trim()?.ifEmpty { null } }
            val endpoint = get(ENDPOINT_PROPERTY) ?: return null
            return AiConfiguration(
                endpoint = endpoint,
                model = requireNotNull(get(MODEL_PROPERTY)) { "you need to specify the $MODEL_PROPERTY property" },
                provider = requireNotNull(get(PROVIDER_PROPERTY)) { "you need to specify the $PROVIDER_PROPERTY property" },
                apiKey = get(API_KEY_PROPERTY),
                redisUrl = get(REDIS_URL_PROPERTY),
                cacheExpiration = Duration.ofDays(get(CACHE_DAYS_PROPERTY)?.toLong() ?: DEFAULT_CACHE_DAYS),
            )
        }
    }
}
