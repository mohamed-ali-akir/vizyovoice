package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandValidator
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class SeekTest {
    private val log = DeviceLog()
    private val media = FakeMedia(log)
    private val validator = CommandValidator()
    private val available = AvailableActions(setOf(KnownApp.YOUTUBE), setOf("mode film"))
    private val executor =
        CommandExecutor(
            FakeVolume(50, log),
            FakeLauncher(log = log),
            media,
            FakeTimer(log),
            InMemoryStorage(),
            validator,
            FakeVideoFinder(),
        )

    @Test
    fun `seeks to an absolute position and announces it as a clock time`() =
        runTest {
            val report = executor.execute(listOf(Command.SeekTo(600), Command.SeekTo(4830), Command.SeekTo(0)), available)

            log.calls shouldContainExactly listOf("seekTo:600000", "seekTo:4830000", "seekTo:0")
            report.phrases shouldContainExactly listOf("Lecture à 10:00", "Lecture à 1:20:30", "Lecture à 0:00")
        }

    @Test
    fun `seeks by a duration in both directions`() =
        runTest {
            val report = executor.execute(listOf(Command.SeekBy(120), Command.SeekBy(-90), Command.SeekBy(3605)), available)

            log.calls shouldContainExactly listOf("seekBy:120000", "seekBy:-90000", "seekBy:3605000")
            report.phrases shouldContainExactly listOf("Avance de 2 min", "Retour de 1 min 30 s", "Avance de 1 h 5 s")
        }

    @Test
    fun `a seek without any player is a clear failure`() =
        runTest {
            media.seekOk = false

            executor.execute(listOf(Command.SeekTo(600)), available).failure shouldBe
                DomainError.ExecutionFailed("déplacement dans la vidéo (aucune vidéo en lecture ?)")
        }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 21600])
    fun `positions from 0 to 6 hours are accepted`(seconds: Int) {
        validator.validate(Command.SeekTo(seconds), available).shouldBeInstanceOf<Outcome.Success<Command>>()
    }

    @ParameterizedTest
    @ValueSource(ints = [-1, 21601])
    fun `positions outside 0 to 6 hours are rejected`(seconds: Int) {
        (validator.validate(Command.SeekTo(seconds), available) as Outcome.Failure).error shouldBe DomainError.SeekOutOfRange(seconds)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 21601, -21601])
    fun `a zero or longer than 6 hours move is rejected`(seconds: Int) {
        (validator.validate(Command.SeekBy(seconds), available) as Outcome.Failure).error shouldBe DomainError.SeekOutOfRange(seconds)
    }
}
