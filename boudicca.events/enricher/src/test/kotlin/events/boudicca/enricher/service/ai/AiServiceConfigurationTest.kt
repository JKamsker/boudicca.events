package events.boudicca.enricher.service.ai

import assertk.assertThat
import assertk.assertions.isEqualTo
import base.boudicca.ai.AiService
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class AiServiceConfigurationTest {
    private val contextRunner = ApplicationContextRunner().withUserConfiguration(AiServiceConfiguration::class.java)

    @Test
    fun shouldBeDisabledWithoutEndpoint() {
        assertThat(isEnabled()).isEqualTo(false)
        assertThat(isEnabled("boudicca.ai.endpoint=")).isEqualTo(false)
    }

    @Test
    fun shouldBeEnabledWithEndpoint() {
        assertThat(isEnabled("boudicca.ai.endpoint=http://localhost/v1", "boudicca.ai.provider=ollama", "boudicca.ai.model=foo")).isEqualTo(true)
    }

    private fun isEnabled(vararg properties: String): Boolean {
        var enabled = false
        contextRunner.withPropertyValues(*properties).run { enabled = it.getBeanProvider(AiService::class.java).getIfAvailable() != null }
        return enabled
    }
}
