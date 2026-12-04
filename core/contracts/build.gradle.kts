plugins {
    alias(libs.plugins.vizyo.jvm.library)
    alias(libs.plugins.vizyo.serialization)
}

dependencies {
    api(libs.kotlinx.serialization.json)
}
