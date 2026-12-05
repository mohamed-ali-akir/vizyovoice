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

    // Robolectric for the overlays (JUnit 4 runner, run on the JUnit Platform by the vintage engine).
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.vintage.engine)
}
