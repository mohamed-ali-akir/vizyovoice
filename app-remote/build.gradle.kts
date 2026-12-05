plugins {
    alias(libs.plugins.vizyo.android.application)
    alias(libs.plugins.vizyo.compose)
}

android {
    namespace = "dev.vizyovoice.remote"
    defaultConfig {
        applicationId = "dev.vizyovoice.remote"
        minSdk = 26
    }
    // Robolectric renders the screens in unit tests (screenshots of the simple mode).
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    // The phone only knows the wire contract: never the domain nor an adapter.
    implementation(project(":core:contracts"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.websockets)
    implementation(libs.ktor.serialization.kotlinx.json)

    testImplementation(libs.ktor.client.mock)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
    debugImplementation(libs.compose.ui.test.manifest)
}
