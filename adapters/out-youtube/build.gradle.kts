plugins {
    alias(libs.plugins.vizyo.jvm.library)
    alias(libs.plugins.vizyo.serialization)
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)

    testImplementation(libs.ktor.client.mock)
}
