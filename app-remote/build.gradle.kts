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
}

dependencies {
    implementation(project(":core:contracts"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.material3)
}
