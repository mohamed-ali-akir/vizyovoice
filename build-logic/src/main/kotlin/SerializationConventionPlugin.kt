import org.gradle.api.Plugin
import org.gradle.api.Project

/** kotlinx.serialization compiler plugin (its classpath lives in build-logic, so it is applied from here). */
class SerializationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
    }
}
