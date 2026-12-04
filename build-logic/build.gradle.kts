plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.compose.compiler.gradle.plugin)
    implementation(libs.serialization.gradle.plugin)
    implementation(libs.detekt.gradle.plugin)
    implementation(libs.kover.gradle.plugin)
    implementation(libs.ktlint.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("jvmLibrary") {
            id = "vizyo.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("androidLibrary") {
            id = "vizyo.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidApplication") {
            id = "vizyo.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("serialization") {
            id = "vizyo.serialization"
            implementationClass = "SerializationConventionPlugin"
        }
        register("compose") {
            id = "vizyo.compose"
            implementationClass = "ComposeConventionPlugin"
        }
    }
}
