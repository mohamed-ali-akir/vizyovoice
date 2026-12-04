package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.error.errorOrNull
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.service.CommandValidator
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class CommandValidatorTest {
    private val validator = CommandValidator()

    private fun check(
        command: Command,
        available: AvailableActions = allApps,
    ) = validator.validate(command, available)

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 50, 100])
    fun `volume inside 0-100 is accepted`(level: Int) {
        check(Command.SetVolume(level)).shouldBeInstanceOf<Outcome.Success<Command>>()
    }

    @ParameterizedTest
    @ValueSource(ints = [-1, 101, 1000])
    fun `volume outside 0-100 is rejected`(level: Int) {
        check(Command.SetVolume(level)).errorOrNull() shouldBe DomainError.VolumeOutOfRange(level)
    }

    @ParameterizedTest
    @ValueSource(ints = [-100, -30, -1, 1, 70, 100])
    fun `volume delta up to 100 points is accepted`(delta: Int) {
        check(Command.AdjustVolume(delta)).shouldBeInstanceOf<Outcome.Success<Command>>()
    }

    @ParameterizedTest
    @ValueSource(ints = [-101, 0, 101])
    fun `zero or too large delta is rejected`(delta: Int) {
        check(Command.AdjustVolume(delta)).errorOrNull() shouldBe DomainError.VolumeDeltaOutOfRange(delta)
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 30, 240])
    fun `sleep timer within 1-240 minutes is accepted`(minutes: Int) {
        check(Command.SleepTimer(minutes)).shouldBeInstanceOf<Outcome.Success<Command>>()
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 241, -5])
    fun `sleep timer outside 1-240 minutes is rejected`(minutes: Int) {
        check(Command.SleepTimer(minutes)).errorOrNull() shouldBe DomainError.SleepTimerOutOfRange(minutes)
    }

    @Test
    fun `message of 200 characters passes, 201 fails, blank fails`() {
        check(Command.ShowMessage("x".repeat(200))).shouldBeInstanceOf<Outcome.Success<Command>>()
        check(Command.ShowMessage("x".repeat(201))).errorOrNull() shouldBe DomainError.MessageTooLong(201)
        check(Command.ShowMessage("   ")).errorOrNull() shouldBe DomainError.MessageBlank
    }

    @Test
    fun `search query of 100 characters passes, 101 fails, blank fails`() {
        check(Command.Search(KnownApp.YOUTUBE, "q".repeat(100))).shouldBeInstanceOf<Outcome.Success<Command>>()
        check(Command.Search(KnownApp.YOUTUBE, "q".repeat(101))).errorOrNull() shouldBe DomainError.QueryTooLong(101)
        check(Command.Search(KnownApp.YOUTUBE, " ")).errorOrNull() shouldBe DomainError.QueryBlank
    }

    @Test
    fun `only installed apps can be launched or searched`() {
        val onlyYoutube = AvailableActions(setOf(KnownApp.YOUTUBE), emptySet())
        check(Command.LaunchApp(KnownApp.YOUTUBE), onlyYoutube).shouldBeInstanceOf<Outcome.Success<Command>>()
        check(Command.LaunchApp(KnownApp.KODI), onlyYoutube).errorOrNull() shouldBe DomainError.AppNotInstalled(KnownApp.KODI)
        check(Command.Search(KnownApp.NETFLIX, "dune"), onlyYoutube).errorOrNull() shouldBe
            DomainError.AppNotInstalled(KnownApp.NETFLIX)
    }

    @Test
    fun `media commands are always valid`() {
        MediaAction.entries.forEach { check(Command.Media(it)).shouldBeInstanceOf<Outcome.Success<Command>>() }
    }

    @Test
    fun `macro must exist, name compared normalized`() {
        check(Command.RunMacro("  Mode   FILM ")).shouldBeInstanceOf<Outcome.Success<Command>>()
        check(Command.RunMacro("inconnue")).errorOrNull() shouldBe DomainError.UnknownMacro("inconnue")
    }

    @Test
    fun `utterance with no command is not understood`() {
        validator.validateUtterance(emptyList(), allApps).errorOrNull() shouldBe DomainError.NotUnderstood
    }

    @Test
    fun `five commands pass, six are rejected`() {
        val five = List(5) { Command.Media(MediaAction.PLAY) }
        validator.validateUtterance(five, allApps).shouldBeInstanceOf<Outcome.Success<List<Command>>>()
        validator.validateUtterance(five + Command.Media(MediaAction.PAUSE), allApps).errorOrNull() shouldBe
            DomainError.TooManyCommands(6)
    }

    @Test
    fun `one invalid command rejects the whole utterance`() {
        val commands = listOf(Command.SetVolume(40), Command.SetVolume(400), Command.LaunchApp(KnownApp.YOUTUBE))
        validator.validateUtterance(commands, allApps).errorOrNull() shouldBe DomainError.VolumeOutOfRange(400)
    }

    @Test
    fun `macro validation normalizes the name and checks size, nesting and content`() {
        val ok = validator.validateMacro(Macro("  Mode  Film ", listOf(Command.SetVolume(30))), allApps)
        (ok as Outcome.Success).value.name shouldBe "mode film"

        validator.validateMacro(Macro(" ", listOf(Command.SetVolume(30))), allApps).errorOrNull() shouldBe
            DomainError.MacroNameInvalid
        validator.validateMacro(Macro("x".repeat(41), listOf(Command.SetVolume(30))), allApps).errorOrNull() shouldBe
            DomainError.MacroNameInvalid
        validator.validateMacro(Macro("vide", emptyList()), allApps).errorOrNull() shouldBe DomainError.MacroSizeInvalid(0)
        validator.validateMacro(Macro("long", List(11) { Command.SetVolume(1) }), allApps).errorOrNull() shouldBe
            DomainError.MacroSizeInvalid(11)
        validator.validateMacro(Macro("boucle", listOf(Command.RunMacro("mode film"))), allApps).errorOrNull() shouldBe
            DomainError.NestedMacro
        validator.validateMacro(Macro("bad", listOf(Command.SetVolume(-3))), allApps).errorOrNull() shouldBe
            DomainError.VolumeOutOfRange(-3)
    }

    @Test
    fun `every error carries a French message`() {
        DomainError.TooManyCommands(6).message shouldBe "Trop d'actions dans une seule phrase (6, maximum 5)."
        DomainError.AppNotInstalled(KnownApp.KODI).message shouldBe "Kodi n'est pas installée sur le projecteur."
    }
}
