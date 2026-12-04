plugins {
    alias(libs.plugins.vizyo.jvm.library)
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.core)
}
