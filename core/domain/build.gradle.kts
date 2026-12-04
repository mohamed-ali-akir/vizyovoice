plugins {
    alias(libs.plugins.vizyo.jvm.library)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.konsist)
}

kover {
    reports {
        verify {
            rule("Domain line coverage") {
                minBound(80)
            }
        }
    }
}

tasks.named("check") {
    dependsOn("koverVerify")
}
