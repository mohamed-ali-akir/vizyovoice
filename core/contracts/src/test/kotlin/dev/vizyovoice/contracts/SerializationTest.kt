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
                CommandDto.PlayVideo("MrBeast", latest = true),
                CommandDto.SeekTo(600),
                CommandDto.SeekBy(-30),
            )
        val macro = MacroDto("tout", all)
        json.decodeFromString(MacroDto.serializer(), json.encodeToString(MacroDto.serializer(), macro)) shouldBe macro
    }

    @Test
    fun `seek commands use snake_case type names`() {
        json.encodeToString(CommandDto.serializer(), CommandDto.SeekTo(600)) shouldBe """{"type":"seek_to","seconds":600}"""
        json.encodeToString(CommandDto.serializer(), CommandDto.SeekBy(-30)) shouldBe """{"type":"seek_by","seconds":-30}"""
    }

    @Test
    fun `unknown fields are ignored and null error code is omitted`() {
        json.decodeFromString(UtteranceRequest.serializer(), """{"text":"pause","lang":"fr"}""") shouldBe UtteranceRequest("pause")
        json.encodeToString(FeedbackDto.serializer(), FeedbackDto(true, "Pause")) shouldContain "\"offline\":false"
        json.encodeToString(FeedbackDto.serializer(), FeedbackDto(true, "Pause")).contains("errorCode") shouldBe false
    }

    @Test
    fun `the phone decodes a command type it does not know as Unsupported, the projector refuses it`() {
        val feedback = """{"success":true,"message":"ok","executed":[{"type":"future_cmd","x":1},{"type":"disable_debugging"}]}"""
        Api.clientJson.decodeFromString(FeedbackDto.serializer(), feedback).executed shouldBe
            listOf(CommandDto.Unsupported, CommandDto.DisableDebugging)
        runCatching { Api.json.decodeFromString(FeedbackDto.serializer(), feedback) }.isFailure shouldBe true
    }
}
