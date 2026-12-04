import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android library (projector-side adapters). AGP 9 compiles Kotlin itself (built-in Kotlin). */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.library")
            extensions.configure<LibraryExtension> {
                compileSdk {
                    version = release(COMPILE_SDK) { minorApiLevel = COMPILE_SDK_MINOR }
                }
                defaultConfig {
                    minSdk = PROJECTOR_MIN_SDK
                }
                compileOptions {
                    sourceCompatibility = JavaVersion.toVersion(JAVA_TARGET)
                    targetCompatibility = JavaVersion.toVersion(JAVA_TARGET)
                }
                testOptions {
                    unitTests.isReturnDefaultValues = true
                }
            }
            configureQuality()
            configureUnitTests()
        }
}
