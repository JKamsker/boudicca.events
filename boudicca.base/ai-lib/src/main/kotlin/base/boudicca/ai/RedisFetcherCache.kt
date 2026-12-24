package base.boudicca.ai

import base.boudicca.fetcher.FetcherCache
import redis.clients.jedis.UnifiedJedis
import redis.clients.jedis.params.SetParams
import java.time.Duration

/**
 * cache which saves its entries in a redis server, where they will be deleted after the expiration
 */
class RedisFetcherCache(
    private val redis: UnifiedJedis,
    private val expiration: Duration,
    private val keyPrefix: String = "boudicca:",
) : FetcherCache {
    override fun containsEntry(key: String): Boolean = redis.exists(keyPrefix + key)

    override fun getEntry(key: String): String = getEntryOrNull(key) ?: throw IllegalArgumentException("cache does not contain key $key")

    // entries can expire between containsEntry() and getEntry(), so do it with one call
    override fun getEntryOrNull(key: String): String? = redis.get(keyPrefix + key)

    override fun putEntry(
        key: String,
        entry: String,
    ) {
        redis.set(keyPrefix + key, entry, SetParams().ex(expiration.toSeconds()))
    }
}
