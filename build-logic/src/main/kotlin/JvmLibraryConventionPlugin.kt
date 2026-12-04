import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** Pure Kotlin/JVM module (domain, contracts, JVM adapters). Bytecode stays at Java 17 for Android consumers. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            pluginManager.apply("org.jetbrains.kotlinx.kover")
            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = JavaVersion.toVersion(JAVA_TARGET)
                targetCompatibility = JavaVersion.toVersion(JAVA_TARGET)
            }
            extensions.configure<KotlinJvmProjectExtension> {
                compilerOptions {
                    jvmTarget.set(JvmTarget.fromTarget(JAVA_TARGET.toString()))
                    allWarningsAsErrors.set(false)
                }
            }
            configureQuality()
            configureUnitTests()
        }
}
