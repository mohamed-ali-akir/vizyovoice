package dev.vizyovoice.remote.ui

import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.testing.FakeProjectorApi
import dev.vizyovoice.remote.testing.MainDispatcherExtension
import dev.vizyovoice.remote.ui.macros.MAX_COMMANDS_PER_MACRO
import dev.vizyovoice.remote.ui.macros.MacrosViewModel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class MacrosViewModelTest {
    private val api = FakeProjectorApi()
    private var unauthorizedCalls = 0
    private val viewModel = MacrosViewModel(api) { unauthorizedCalls++ }
    private val film = MacroDto("mode film", listOf(CommandDto.SetVolume(35), CommandDto.LaunchApp(AppDto.NETFLIX)))
    private val apero = MacroDto("apéro", listOf(CommandDto.AdjustVolume(-10)))

    @Test
    fun `refresh lists the macros sorted by name`() =
        runTest {
            api.macrosResult = ApiResult.Success(listOf(film, apero))
            viewModel.refresh()
            viewModel.state.value.macros shouldContainExactly listOf(apero, film)
            viewModel.state.value.loading shouldBe false
        }

    @Test
    fun `refresh failure shows a retryable error`() =
        runTest {
            api.macrosResult = FakeProjectorApi.unreachable
            viewModel.refresh()
            viewModel.state.value.error shouldBe UiText.Res(R.string.error_unreachable)
            viewModel.state.value.canRetry shouldBe true
        }

    @Test
    fun `delete asks for confirmation then removes the macro`() =
        runTest {
            api.macrosResult = ApiResult.Success(listOf(film, apero))
            viewModel.refresh()

            viewModel.requestDelete("mode film")
            viewModel.state.value.pendingDelete shouldBe "mode film"
            api.deleted.shouldBeEmpty()

            viewModel.confirmDelete()
            api.deleted shouldContainExactly listOf("mode film")
            viewModel.state.value.macros shouldContainExactly listOf(apero)
            viewModel.state.value.pendingDelete
                .shouldBeNull()
        }

    @Test
    fun `cancelled delete does nothing`() =
        runTest {
            viewModel.requestDelete("mode film")
            viewModel.cancelDelete()
            viewModel.confirmDelete()
            api.deleted.shouldBeEmpty()
        }

    @Test
    fun `editor requires a name and at least one command`() =
        runTest {
            viewModel.openEditor()
            viewModel.save()
            viewModel.state.value.editor
                ?.error shouldBe UiText.Res(R.string.macro_error_name)

            viewModel.onNameChange("mode film")
            viewModel.save()
            viewModel.state.value.editor
                ?.error shouldBe UiText.Res(R.string.macro_error_empty)
            api.saved.shouldBeEmpty()
        }

    @Test
    fun `commands are capped at the macro limit and can be removed`() {
        viewModel.openEditor()
        repeat(MAX_COMMANDS_PER_MACRO + 2) { viewModel.addCommand(CommandDto.AdjustVolume(10)) }
        viewModel.state.value.editor
            ?.commands
            .shouldNotBeNull()
            .shouldHaveSize(MAX_COMMANDS_PER_MACRO)

        viewModel.removeCommand(0)
        viewModel.state.value.editor
            ?.commands
            .shouldNotBeNull()
            .shouldHaveSize(MAX_COMMANDS_PER_MACRO - 1)
    }

    @Test
    fun `saving posts the macro, closes the editor and refreshes`() =
        runTest {
            api.macrosResult = ApiResult.Success(listOf(film))
            viewModel.openEditor()
            viewModel.onNameChange("  mode film ")
            viewModel.addCommand(CommandDto.SetVolume(35))
            viewModel.addCommand(CommandDto.LaunchApp(AppDto.NETFLIX))
            viewModel.save()

            api.saved shouldContainExactly listOf(film)
            viewModel.state.value.editor
                .shouldBeNull()
            viewModel.state.value.macros shouldContainExactly listOf(film)
        }

    @Test
    fun `a macro refused by the projector shows its message in the editor`() =
        runTest {
            api.saveResult = ApiResult.Failure(ApiError.Rejected("Le message est trop long."))
            viewModel.openEditor()
            viewModel.onNameChange("x")
            viewModel.addCommand(CommandDto.ShowMessage("…"))
            viewModel.save()

            viewModel.state.value.editor
                ?.error shouldBe UiText.Raw("Le message est trop long.")
            viewModel.state.value.editor
                ?.saving shouldBe false
        }

    @Test
    fun `401 hands over to the pairing screen`() =
        runTest {
            api.macrosResult = ApiResult.Failure(ApiError.Unauthorized)
            viewModel.refresh()
            unauthorizedCalls shouldBe 1
        }
}
