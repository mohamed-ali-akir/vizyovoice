plugins {
    alias(libs.plugins.vizyo.android.application)
    alias(libs.plugins.vizyo.compose)
}

android {
    namespace = "dev.vizyovoice.hub"
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        applicationId = "dev.vizyovoice.hub"
        buildConfigField("String", "HUB_VERSION", "\"0.1.0\"")
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:contracts"))
    implementation(project(":adapters:in-http"))
    implementation(project(":adapters:out-llm-ollama"))
    implementation(project(":adapters:out-llm-rules"))
    implementation(project(":adapters:out-android"))
    implementation(project(":adapters:out-storage"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.tv.material)
    implementation(libs.compose.material3)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.service)
    runtimeOnly(libs.slf4j.nop)

    testImplementation(libs.koin.test)
    testImplementation(libs.ktor.client.core)
}
