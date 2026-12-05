package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.port.outbound.ClickResult
import dev.vizyovoice.domain.port.outbound.NavigationPort
import dev.vizyovoice.domain.port.outbound.PressResult
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.NavigationService
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class NavigationServiceTest {
    private class FakeNavigation(
        var works: Boolean = true,
        var onScreen: Set<String> = setOf("Profil"),
        /** Presses that still move something before the edge of the list. */
        var room: Int = 100,
    ) : NavigationPort {
        val pressed = mutableListOf<NavKey>()
        val clicked = mutableListOf<String>()

        override suspend fun press(key: NavKey): PressResult =
            when {
                !works -> {
                    PressResult.UNAVAILABLE
                }

                room == 0 -> {
                    PressResult.NOTHING
                }

                else -> {
                    PressResult.PRESSED.also {
                        room--
                        pressed += key
                    }
                }
            }

        override suspend fun click(text: String): ClickResult {
            clicked += text
            return when {
                !works -> ClickResult.UNAVAILABLE
                text == "Grisé" -> ClickResult.REFUSED
                text in onScreen -> ClickResult.CLICKED
                else -> ClickResult.NOT_FOUND
            }
        }
    }

    private val navigation = FakeNavigation()
    private val service = NavigationService(navigation, pauseMillis = 0)

    @Test
    fun `keys are pressed as many times as asked`(): Unit =
        runBlocking {
            service.run(Command.Navigate(NavKey.DOWN)) shouldBe Outcome.Success("Flèche bas")
            service.run(Command.Navigate(NavKey.RIGHT, 3)) shouldBe Outcome.Success("Flèche droite × 3")
            navigation.pressed shouldBe listOf(NavKey.DOWN, NavKey.RIGHT, NavKey.RIGHT, NavKey.RIGHT)
            service.run(Command.Ask("x")) shouldBe null
        }

    @Test
    fun `a click names what was clicked, or says it is not on screen`(): Unit =
        runBlocking {
            service.run(Command.ClickText("  Profil ")) shouldBe Outcome.Success("« Profil » sélectionné")
            service.run(Command.ClickText("Films")) shouldBe Outcome.Failure(DomainError.TextNotOnScreen("Films"))
            service.run(Command.ClickText("Grisé")) shouldBe Outcome.Failure(DomainError.ClickRefused("Grisé"))
            navigation.clicked shouldBe listOf("Profil", "Films", "Grisé")
        }

    @Test
    fun `at the edge of a list the presses stop, and the answer says how many moved`(): Unit =
        runBlocking {
            navigation.room = 2
            service.run(Command.Navigate(NavKey.DOWN, 5)) shouldBe Outcome.Success("Flèche bas × 2")
            service.run(Command.Navigate(NavKey.DOWN)) shouldBe Outcome.Failure(DomainError.NothingToSelect)
            navigation.pressed.size shouldBe 2
        }

    @Test
    fun `without the accessibility service nothing is pressed and the reason is given`(): Unit =
        runBlocking {
            navigation.works = false
            service.run(Command.Navigate(NavKey.OK, 2)) shouldBe Outcome.Failure(DomainError.NavigationUnavailable)
            service.run(Command.ClickText("Profil")) shouldBe Outcome.Failure(DomainError.NavigationUnavailable)
            navigation.pressed shouldBe emptyList()
        }

    @Test
    fun `repeats and click texts are bounded`() {
        val validator = CommandValidator()
        val available = allApps
        validator.validate(Command.Navigate(NavKey.UP, 10), available) shouldBe Outcome.Success(Command.Navigate(NavKey.UP, 10))
        (validator.validate(Command.Navigate(NavKey.UP, 11), available) is Outcome.Failure) shouldBe true
        (validator.validate(Command.Navigate(NavKey.UP, 0), available) is Outcome.Failure) shouldBe true
        (validator.validate(Command.ClickText(" "), available) is Outcome.Failure) shouldBe true
        (validator.validate(Command.ClickText("x".repeat(61)), available) is Outcome.Failure) shouldBe true
    }
}
