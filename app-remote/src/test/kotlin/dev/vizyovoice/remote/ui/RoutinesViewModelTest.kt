package dev.vizyovoice.remote.ui

import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.testing.FakeProjectorApi
import dev.vizyovoice.remote.testing.MainDispatcherExtension
import dev.vizyovoice.remote.ui.routines.RoutineKind
import dev.vizyovoice.remote.ui.routines.RoutinesViewModel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.DayOfWeek

@ExtendWith(MainDispatcherExtension::class)
class RoutinesViewModelTest {
    private val api = FakeProjectorApi()
    private var unauthorized = 0
    private val viewModel = RoutinesViewModel(api) { unauthorized++ }
    private val reminder = RoutineDto("rappel 18 h 30 linge", 18 * 60 + 30, listOf(CommandDto.Announce("linge")), once = true)
    private val morning = RoutineDto("07:00 Bonjour", 7 * 60, listOf(CommandDto.Announce("Bonjour")))

    @Test
    fun `refresh lists routines by time and offers the stored macros`() =
        runTest {
            api.routinesResult = ApiResult.Success(listOf(reminder, morning))
            api.macrosResult = ApiResult.Success(listOf(MacroDto("mode film", listOf(CommandDto.SetVolume(30)))))
            viewModel.refresh()
            viewModel.state.value.routines shouldBe listOf(morning, reminder)
            viewModel.state.value.macros shouldBe listOf("mode film")
            viewModel.state.value.loading shouldBe false
        }

    @Test
    fun `a spoken reminder on chosen days is saved, named after its time and words`() =
        runTest {
            viewModel.openEditor()
            viewModel.edit { copy(message = "  Prière du vendredi ", minuteOfDay = 12 * 60 + 45) }
            viewModel.toggleDay(DayOfWeek.FRIDAY)
            viewModel.toggleDay(DayOfWeek.MONDAY)
            viewModel.toggleDay(DayOfWeek.MONDAY)
            viewModel.save()
            val saved = api.savedRoutines.single()
            saved.copy(name = "") shouldBe
                RoutineDto("", 12 * 60 + 45, listOf(CommandDto.Announce("Prière du vendredi")), listOf("FRIDAY"))
            saved.name shouldStartWith "12:45 Prière du vendredi #"
            viewModel.state.value.editor
                .shouldBeNull()
            viewModel.state.value.routines.size shouldBe 1
        }

    @Test
    fun `a planned macro needs a macro, a refusal keeps the editor open with the reason`() =
        runTest {
            viewModel.openEditor()
            viewModel.edit { copy(kind = RoutineKind.MACRO) }
            viewModel.save()
            viewModel.state.value.editor
                ?.error shouldBe UiText.Res(R.string.routine_macro_missing)
            api.savedRoutines.shouldBeEmpty()

            api.saveRoutineError = ApiError.Rejected("Trop de routines (30 maximum) : supprimez-en une d'abord.")
            viewModel.edit { copy(macro = "mode film") }
            viewModel.save()
            viewModel.state.value.editor
                ?.error shouldBe UiText.Raw("Trop de routines (30 maximum) : supprimez-en une d'abord.")
            viewModel.state.value.editor
                ?.saving shouldBe false
        }

    @Test
    fun `routines that differ only by their days or after 40 letters keep distinct names`() =
        runTest {
            fun save(
                text: String,
                vararg days: DayOfWeek,
            ) {
                viewModel.openEditor()
                viewModel.edit { copy(message = text, minuteOfDay = 8 * 60) }
                days.forEach(viewModel::toggleDay)
                viewModel.save()
            }
            val long = "Penser à prendre le cartable et la gourde "
            save("Bonjour")
            save("Bonjour", DayOfWeek.MONDAY)
            save("Bonjour", DayOfWeek.TUESDAY)
            save(long + "rouge")
            save(long + "bleue")
            val names = api.savedRoutines.map { it.name }
            names.first() shouldBe "08:00 Bonjour"
            names.toSet().size shouldBe 5
            names.forEach { it.length shouldBeLessThanOrEqual 40 }
        }

    @Test
    fun `prayer alerts are loaded with the routines and changed one prayer at a time`() =
        runTest {
            viewModel.refresh()
            viewModel.state.value.alerts["FAJR"] shouldBe "DISCREET"
            viewModel.setAlert("FAJR", "OFF")
            api.alerts["FAJR"] shouldBe "OFF"
            viewModel.state.value.alerts["FAJR"] shouldBe "OFF"
            viewModel.state.value.alerts["ASR"] shouldBe "FULL"

            api.alertsError = ApiError.Unauthorized
            viewModel.setAlert("ASR", "OFF")
            unauthorized shouldBe 1
            // An older projector without the route: the card is hidden, the routines still show.
            api.alertsError = ApiError.NotFound(null)
            viewModel.refresh()
            viewModel.state.value.alerts shouldBe emptyMap()
            viewModel.state.value.error shouldBe null
        }

    @Test
    fun `kid mode is loaded with the routines and saved whole`() =
        runTest {
            api.kidMode = api.kidMode.copy(usedToday = 20)
            viewModel.refresh()
            viewModel.state.value.kidMode
                ?.usedToday shouldBe 20
            viewModel.changeKidMode { copy(enabled = true, channels = channels + "Cuisine Ensemble") }
            api.kidMode.enabled shouldBe true
            viewModel.state.value.kidMode
                ?.channels shouldBe listOf("Cuisine Ensemble")
            viewModel.state.value.kidMode
                ?.usedToday shouldBe 20
        }

    @Test
    fun `delete removes it, an expired pairing goes back to pairing`() =
        runTest {
            api.routinesResult = ApiResult.Success(listOf(reminder))
            viewModel.refresh()
            viewModel.delete(reminder.name)
            api.deletedRoutines shouldBe listOf(reminder.name)
            viewModel.state.value.routines
                .shouldBeEmpty()

            api.routinesResult = ApiResult.Failure(ApiError.Unauthorized)
            viewModel.refresh()
            unauthorized shouldBe 1
        }
}
