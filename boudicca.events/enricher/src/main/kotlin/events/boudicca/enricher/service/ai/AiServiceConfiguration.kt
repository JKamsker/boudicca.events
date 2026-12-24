package events.boudicca.enricher.service.ai

import base.boudicca.ai.AiConfiguration
import base.boudicca.ai.AiService
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment

/**
 * provides the AiService for enrichers. it is optional, so inject it as ObjectProvider<AiService>
 */
@Configuration
class AiServiceConfiguration {
    @Bean
    @ConditionalOnProperty(AiConfiguration.ENDPOINT_PROPERTY)
    fun aiService(environment: Environment): AiService = AiService.create(environment::getProperty)!!
}
