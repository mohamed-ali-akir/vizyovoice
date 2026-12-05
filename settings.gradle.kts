pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "vizyovoice"

include(
    ":core:domain",
    ":core:contracts",
    ":adapters:in-http",
    ":adapters:out-llm-ollama",
    ":adapters:out-llm-rules",
    ":adapters:out-android",
    ":adapters:out-storage",
    ":adapters:out-youtube",
    ":adapters:out-mawaqit",
    ":adapters:out-quran",
    ":adapters:out-weather",
    ":adapters:out-voice",
    ":app-projector",
    ":app-remote",
    ":eval",
)
