plugins {
    alias(libs.plugins.vizyo.jvm.library)
    application
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":adapters:out-llm-rules"))
    implementation(project(":adapters:out-llm-ollama"))
    implementation(libs.kotlinx.coroutines.core)
}

application {
    mainClass.set("dev.vizyovoice.eval.EvalMainKt")
}

// Paths in EvalMain (eval/utterances.csv, eval/REPORT.md) are relative to the repository root.
tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
