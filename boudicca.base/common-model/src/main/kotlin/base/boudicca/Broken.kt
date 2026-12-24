package base.boudicca

import java.lang.annotation.Inherited

/**
 * marks an eventcollector or enricher as broken, for example because the website it collects from has changed.
 * broken services stay in the code, but will not be executed in production.
 *
 * the "autofix-broken" github workflow lists everything with this annotation, lets an ai try to fix it, and creates a pull request.
 * the workflow reads the sourcecode, so please only use named arguments with plain string literals. see docs/tech/BROKEN_SERVICES.md
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Inherited // so proxies created by spring are also seen as broken
annotation class Broken(
    /**
     * what is broken? the more precise, the better the chance for an automatic fix
     */
    val reason: String,
    /**
     * date since when it is broken, as yyyy-MM-dd
     */
    val since: String = "",
    /**
     * url of the issue about this problem, if there is any
     */
    val issue: String = "",
)

fun Any.getBrokenAnnotation(): Broken? = this.javaClass.getAnnotation(Broken::class.java)
