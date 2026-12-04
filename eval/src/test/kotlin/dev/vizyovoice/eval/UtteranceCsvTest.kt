package dev.vizyovoice.eval

import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import java.io.File

class UtteranceCsvTest {
    @Test
    fun `parses every command format and none`() {
        val cases =
            UtteranceCsv.parse(
                listOf(
                    "utterance;expected",
                    "mets le son à 40;set_volume:40",
                    "# a comment",
                    "",
                    "plus fort et lance youtube;adjust_volume:+10 | launch_app:YOUTUBE",
                    "moins fort;adjust_volume:-10",
                    "cherche lofi: hip hop;search:YOUTUBE:lofi: hip hop",
                    "pause;media:PAUSE",
                    "éteins dans 30 minutes;sleep_timer:30",
                    "affiche bonne nuit;show_message:Bonne nuit",
                    "mode film;run_macro:mode film",
                    "appelle maman;none",
                ),
            )

        cases.map { it.utterance } shouldContainExactly
            listOf(
                "mets le son à 40",
                "plus fort et lance youtube",
                "moins fort",
                "cherche lofi: hip hop",
                "pause",
                "éteins dans 30 minutes",
                "affiche bonne nuit",
                "mode film",
                "appelle maman",
            )
        cases.map { it.expected } shouldContainExactly
            listOf(
                listOf(Command.SetVolume(40)),
                listOf(Command.AdjustVolume(10), Command.LaunchApp(KnownApp.YOUTUBE)),
                listOf(Command.AdjustVolume(-10)),
                listOf(Command.Search(KnownApp.YOUTUBE, "lofi: hip hop")),
                listOf(Command.Media(MediaAction.PAUSE)),
                listOf(Command.SleepTimer(30)),
                listOf(Command.ShowMessage("Bonne nuit")),
                listOf(Command.RunMacro("mode film")),
                emptyList(),
            )
    }

    @Test
    fun `rejects a missing header`() {
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf("pause;media:PAUSE")) }
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(emptyList()) }
    }

    @Test
    fun `reports the line number of a malformed line`() {
        val header = UtteranceCsv.HEADER
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf(header, "pause")) }.message shouldContain "Line 2"
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf(header, "", "a;b;c")) }.message shouldContain "Line 3"
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf(header, "pause;rewind:10")) }.message shouldContain "rewind"
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf(header, "pause;launch_app:WINAMP")) }
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf(header, "pause;search:YOUTUBE")) }
        shouldThrow<IllegalArgumentException> { UtteranceCsv.parse(listOf(header, ";media:PAUSE")) }
    }

    @Test
    fun `formats commands back to the csv notation`() {
        val text =
            "set_volume:40 | adjust_volume:+10 | adjust_volume:-20 | launch_app:KODI | search:NETFLIX:dark | " +
                "media:SEEK_BACK | sleep_timer:90 | show_message:Salut | run_macro:je vais dormir"
        CommandCodec.formatList(CommandCodec.parseList(text)) shouldBe text
        CommandCodec.formatList(emptyList()) shouldBe "none"
        CommandCodec.parseList("none").shouldBeEmpty()
    }

    @Test
    fun `the committed evaluation set has 50 valid cases`() {
        val csv = File("utterances.csv")
        UtteranceCsv.parse(csv.readLines(Charsets.UTF_8)).size shouldBe 50
    }
}
