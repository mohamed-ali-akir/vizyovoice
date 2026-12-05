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
    buildTypes {
        release {
            // No R8: the minified build never starts HubService on the projector (ADR-009).
            // A non-debuggable build already stays under the 80 MB RAM budget (docs/DEVICE.md).
            isMinifyEnabled = false
            // Local install only: signed with the debug key until a real release key exists.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    // Robolectric renders the home screen in unit tests (screenshot of the dashboard).
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:contracts"))
    implementation(project(":adapters:in-http"))
    implementation(project(":adapters:out-llm-ollama"))
    implementation(project(":adapters:out-llm-rules"))
    implementation(project(":adapters:out-android"))
    implementation(project(":adapters:out-storage"))
    implementation(project(":adapters:out-youtube"))
    implementation(project(":adapters:out-mawaqit"))
    implementation(project(":adapters:out-quran"))
    implementation(project(":adapters:out-weather"))
    implementation(project(":adapters:out-voice"))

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
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
    debugImplementation(libs.compose.ui.test.manifest)
}
