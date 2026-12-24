package base.boudicca.fetcher

import java.net.URI
import java.net.URISyntaxException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

/**
 * knows when we last sent a request to a host and if it currently has problems
 */
class HostRegistry {
    private val hosts = ConcurrentHashMap<String, HostState>()

    internal fun getHost(url: String): HostState {
        val name = getHostName(url)
        return hosts.computeIfAbsent(name) { HostState(name) }
    }

    private fun getHostName(url: String): String {
        val host =
            try {
                URI(url).host
            } catch (_: URISyntaxException) {
                null // the request itself will fail with a better error message
            }
        return (host ?: url).lowercase().removePrefix("www.")
    }

    companion object {
        /**
         * is used by default, so that everything in this process which sends requests to the same host has to share the delays
         */
        val shared = HostRegistry()
    }
}

/**
 * everything in here must only be accessed while holding the [lock]
 */
internal class HostState(
    val name: String,
) {
    val lock = ReentrantLock()
    var lastRequestEnd: Long? = null
    var lastRequestDuration = 0L
    var failedRequestsInARow = 0
    var blockedUntil = 0L
}
