package dev.vizyovoice.remote.ui

import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.DiscoveredProjector
import dev.vizyovoice.remote.data.Pairing
import dev.vizyovoice.remote.data.ProjectorAddress
import dev.vizyovoice.remote.testing.FakeDiscovery
import dev.vizyovoice.remote.testing.FakePairingApi
import dev.vizyovoice.remote.testing.FakePairingStore
import dev.vizyovoice.remote.testing.MainDispatcherExtension
import dev.vizyovoice.remote.ui.pairing.PairingStep
import dev.vizyovoice.remote.ui.pairing.PairingUiState
import dev.vizyovoice.remote.ui.pairing.PairingViewModel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class PairingViewModelTest {
    private val discovery = FakeDiscovery()
    private val api = FakePairingApi()
    private val store = FakePairingStore()
    private val viewModel = PairingViewModel(discovery, api, store, deviceName = "Pixel 8")
    private val projector = DiscoveredProjector("VizyoHub", ProjectorAddress("192.168.1.50", 8765))

    @Test
    fun `discovered projectors are listed while discovery runs`() =
        runTest {
            viewModel.startDiscovery()
            viewModel.state.value.searching shouldBe true

            discovery.results.emit(listOf(projector))
            viewModel.state.value.discovered shouldContainExactly listOf(projector)

            viewModel.stopDiscovery()
            viewModel.state.value.searching shouldBe false
        }

    @Test
    fun `a discovery failure suggests the manual entry`() =
        runTest {
            discovery.failure = IllegalStateException("NSD failed")
            viewModel.startDiscovery()
            viewModel.state.value.discoveryFailed shouldBe true
            viewModel.state.value.searching shouldBe false
        }

    @Test
    fun `selecting a projector goes to the pin step`() {
        viewModel.select(projector)
        viewModel.state.value.step shouldBe PairingStep.EnterPin
        viewModel.state.value.selected shouldBe projector.address
    }

    @Test
    fun `an invalid manual address is flagged and a valid one is selected`() {
        viewModel.onManualAddressChange("192.168.1")
        viewModel.confirmManualAddress()
        viewModel.state.value.manualAddressInvalid shouldBe true
        viewModel.state.value.step shouldBe PairingStep.ChooseProjector

        viewModel.onManualAddressChange("192.168.1.60:9000")
        viewModel.state.value.manualAddressInvalid shouldBe false
        viewModel.confirmManualAddress()
        viewModel.state.value.selected shouldBe ProjectorAddress("192.168.1.60", 9000)
    }

    @Test
    fun `pin keeps only six digits and enables pairing when complete`() {
        viewModel.select(projector)
        viewModel.onPinChange("12a 34")
        viewModel.state.value.pin shouldBe "1234"
        viewModel.state.value.canPair shouldBe false

        viewModel.onPinChange("12345678")
        viewModel.state.value.pin shouldBe "123456"
        viewModel.state.value.canPair shouldBe true
    }

    @Test
    fun `incomplete pin does not call the projector`() =
        runTest {
            viewModel.select(projector)
            viewModel.onPinChange("123")
            viewModel.pair()
            api.calls.shouldBeEmpty()
        }

    @Test
    fun `successful pairing stores address and token then resets the screen`() =
        runTest {
            viewModel.select(projector)
            viewModel.onPinChange("123456")
            viewModel.pair()

            api.calls shouldContainExactly listOf(Triple(projector.address, "123456", "Pixel 8"))
            store.pairing.value shouldBe Pairing(projector.address, "t".repeat(64))
            viewModel.state.value shouldBe PairingUiState()
        }

    @Test
    fun `wrong pin shows the server message and clears the pin`() =
        runTest {
            api.result = ApiResult.Failure(ApiError.InvalidPin("Code incorrect."))
            viewModel.select(projector)
            viewModel.onPinChange("000000")
            viewModel.pair()

            viewModel.state.value.error shouldBe UiText.Raw("Code incorrect.")
            viewModel.state.value.pin shouldBe ""
            viewModel.state.value.inProgress shouldBe false
            store.pairing.value.shouldBeNull()
        }

    @Test
    fun `expired pin shows the conflict message from the projector`() =
        runTest {
            api.result = ApiResult.Failure(ApiError.PairingConflict("pin_expired", "Le code a expiré, relancez l'appairage."))
            viewModel.select(projector)
            viewModel.onPinChange("123456")
            viewModel.pair()
            viewModel.state.value.error shouldBe UiText.Raw("Le code a expiré, relancez l'appairage.")
        }

    @Test
    fun `unreachable projector shows a clear message`() =
        runTest {
            api.result = ApiResult.Failure(ApiError.Unreachable)
            viewModel.select(projector)
            viewModel.onPinChange("123456")
            viewModel.pair()
            viewModel.state.value.error shouldBe UiText.Res(R.string.error_unreachable)
        }

    @Test
    fun `going back to the projector list clears the pin`() {
        viewModel.select(projector)
        viewModel.onPinChange("123")
        viewModel.backToProjectors()
        viewModel.state.value.step shouldBe PairingStep.ChooseProjector
        viewModel.state.value.pin shouldBe ""
    }
}
