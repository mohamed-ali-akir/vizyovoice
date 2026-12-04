plugins {
    alias(libs.plugins.vizyo.android.application)
    alias(libs.plugins.vizyo.compose)
}

android {
    namespace = "dev.vizyovoice.hub"
    defaultConfig {
        applicationId = "dev.vizyovoice.hub"
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":adapters:in-http"))
    implementation(project(":adapters:out-llm-ollama"))
    implementation(project(":adapters:out-llm-rules"))
    implementation(project(":adapters:out-android"))
    implementation(project(":adapters:out-storage"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.tv.material)
}
