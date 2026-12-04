import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android application (VizyoHub, VizyoRemote). Modules override minSdk when needed. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure<ApplicationExtension> {
                compileSdk {
                    version = release(COMPILE_SDK) { minorApiLevel = COMPILE_SDK_MINOR }
                }
                defaultConfig {
                    minSdk = PROJECTOR_MIN_SDK
                    targetSdk = TARGET_SDK
                    versionCode = 1
                    versionName = "0.1.0"
                }
                compileOptions {
                    sourceCompatibility = JavaVersion.toVersion(JAVA_TARGET)
                    targetCompatibility = JavaVersion.toVersion(JAVA_TARGET)
                }
                testOptions {
                    unitTests.isReturnDefaultValues = true
                }
                packaging {
                    resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/INDEX.LIST", "/META-INF/*.kotlin_module")
                }
            }
            configureQuality()
            configureUnitTests()
        }
}
