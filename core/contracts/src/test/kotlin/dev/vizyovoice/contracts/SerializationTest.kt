package dev.vizyovoice.contracts

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class SerializationTest {
    private val json = Api.json

    @Test
    fun `commands use a snake_case type discriminator`() {
        val encoded = json.encodeToString(CommandRequest.serializer(), CommandRequest(CommandDto.SetVolume(40)))
        encoded shouldBe """{"command":{"type":"set_volume","level":40}}"""
    }

    @Test
    fun `every command round-trips`() {
        val all =
            listOf(
                CommandDto.SetVolume(1),
                CommandDto.AdjustVolume(-10),
                CommandDto.LaunchApp(AppDto.YOUTUBE),
                CommandDto.Search(AppDto.NETFLIX, "dune"),
                CommandDto.Media(MediaActionDto.SEEK_BACK),
                CommandDto.SleepTimer(30),
                CommandDto.ShowMessage("Bonne nuit"),
                CommandDto.RunMacro("mode film"),
            )
        val macro = MacroDto("tout", all)
        json.decodeFromString(MacroDto.serializer(), json.encodeToString(MacroDto.serializer(), macro)) shouldBe macro
    }

    @Test
    fun `unknown fields are ignored and null error code is omitted`() {
        json.decodeFromString(UtteranceRequest.serializer(), """{"text":"pause","lang":"fr"}""") shouldBe UtteranceRequest("pause")
        json.encodeToString(FeedbackDto.serializer(), FeedbackDto(true, "Pause")) shouldContain "\"offline\":false"
        json.encodeToString(FeedbackDto.serializer(), FeedbackDto(true, "Pause")).contains("errorCode") shouldBe false
    }
}
