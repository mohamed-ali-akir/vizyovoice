plugins {
    alias(libs.plugins.vizyo.android.library)
}

android {
    namespace = "dev.vizyovoice.adapters.android"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
}
