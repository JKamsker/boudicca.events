package base.boudicca.api.eventcollector.util

import base.boudicca.ai.AiService
import base.boudicca.api.eventcollector.Configuration

object AiServiceFactory {
    /**
     * the shared AiService for all eventcollectors, or null if the "boudicca.ai.*" properties are not configured.
     * eventcollectors have to be able to work without it
     */
    val aiService: AiService? by lazy { AiService.create(Configuration::getProperty) }
}
