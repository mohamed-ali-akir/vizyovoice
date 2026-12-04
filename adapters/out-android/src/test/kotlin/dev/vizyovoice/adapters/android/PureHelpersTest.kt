package dev.vizyovoice.adapters.android

import dev.vizyovoice.domain.model.KnownApp
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.File

class PureHelpersTest {
    @Test
    fun `volume converts both ways on a 15-step stream`() {
        VolumeScale.toPercent(0, 15) shouldBe 0
        VolumeScale.toPercent(15, 15) shouldBe 100
        VolumeScale.toPercent(9, 15) shouldBe 60
        VolumeScale.toIndex(60, 15) shouldBe 9
        VolumeScale.toIndex(100, 15) shouldBe 15
        VolumeScale.toIndex(150, 15) shouldBe 15
        VolumeScale.toPercent(3, 0) shouldBe 0
    }

    @Test
    fun `a volume change always moves at least one step on a 15-step stream`() {
        VolumeScale.targetIndex(65, currentIndex = 9, max = 15) shouldBe 10
        VolumeScale.targetIndex(63, currentIndex = 9, max = 15) shouldBe 10
        VolumeScale.targetIndex(57, currentIndex = 9, max = 15) shouldBe 8
        VolumeScale.targetIndex(60, currentIndex = 9, max = 15) shouldBe 9
        VolumeScale.targetIndex(100, currentIndex = 15, max = 15) shouldBe 15
        VolumeScale.targetIndex(150, currentIndex = 15, max = 15) shouldBe 15
        VolumeScale.targetIndex(0, currentIndex = 0, max = 15) shouldBe 0
        VolumeScale.targetIndex(30, currentIndex = 0, max = 15) shouldBe 5
    }

    @Test
    fun `every known app has packages, TV build preferred`() {
        KnownApp.entries.forEach { KnownPackages.byApp[it].isNullOrEmpty() shouldBe false }
        KnownPackages.resolve(KnownApp.YOUTUBE) { true } shouldBe "org.smarttube.stable"
        KnownPackages.resolve(KnownApp.YOUTUBE) { !it.contains("smarttube") && !it.startsWith("com.teamsmart") } shouldBe
            "com.google.android.youtube.tv"
        KnownPackages.resolve(KnownApp.YOUTUBE) { it == "com.google.android.youtube" } shouldBe "com.google.android.youtube"
        KnownPackages.resolve(KnownApp.SMARTTUBE) { it == "org.smarttube.beta" } shouldBe "org.smarttube.beta"
        KnownPackages.resolve(KnownApp.KODI) { false } shouldBe null
    }

    @Test
    fun `manifest queries list exactly the known packages`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val declared = Regex("<package android:name=\"([^\"]+)\"").findAll(manifest).map { it.groupValues[1] }.toSet()
        declared shouldBe
            KnownPackages.byApp.values
                .flatten()
                .toSet()
    }

    @Test
    fun `youtube search link is url-encoded`() {
        SearchLinks.youtube("lofi hip hop & café") shouldBe "https://www.youtube.com/results?search_query=lofi+hip+hop+%26+caf%C3%A9"
    }

    @Test
    fun `watch links only accept real video ids`() {
        SearchLinks.youtubeVideo("6C-xmYnZ_Rc") shouldBe "https://www.youtube.com/watch?v=6C-xmYnZ_Rc"
        SearchLinks.youtubeVideo("6C-xmYnZ_Rc&list=x") shouldBe null
        SearchLinks.youtubeVideo("../settings") shouldBe null
        SearchLinks.youtubeVideo("") shouldBe null
    }
}
