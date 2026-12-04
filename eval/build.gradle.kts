plugins {
    alias(libs.plugins.vizyo.jvm.library)
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":adapters:out-llm-rules"))
    implementation(project(":adapters:out-llm-ollama"))
    implementation(libs.kotlinx.coroutines.core)
}
