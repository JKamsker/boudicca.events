package base.boudicca.enricher.service

import base.boudicca.Broken
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.beans.factory.config.BeanFactoryPostProcessor
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory
import org.springframework.beans.factory.support.BeanDefinitionRegistry
import org.springframework.stereotype.Component

/**
 * removes all enrichers annotated with [Broken] before they are created, so that also their scheduled methods and event listeners will not be executed
 */
@Component
class BrokenEnricherRemover : BeanFactoryPostProcessor {
    private val logger = KotlinLogging.logger {}

    override fun postProcessBeanFactory(beanFactory: ConfigurableListableBeanFactory) {
        for (beanName in beanFactory.getBeanNamesForType(Enricher::class.java, true, false)) {
            val broken = beanFactory.findAnnotationOnBean(beanName, Broken::class.java) ?: continue
            logger.warn { "ignoring enricher $beanName because it is marked as broken: ${broken.reason}" }
            (beanFactory as BeanDefinitionRegistry).removeBeanDefinition(beanName)
        }
    }
}
