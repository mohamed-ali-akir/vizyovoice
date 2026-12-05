package dev.vizyovoice.remote.ui

import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.Pairing
import dev.vizyovoice.remote.data.ProjectorAddress
import dev.vizyovoice.remote.data.UiPreferences
import dev.vizyovoice.remote.testing.FakePairingStore
import dev.vizyovoice.remote.testing.MainDispatcherExtension
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class AppViewModelTest {
    private val address = ProjectorAddress("192.168.1.50", 8765)
    private val store = FakePairingStore()

    @Test
    fun `without pairing the pairing screen is shown`() =
        runTest {
            AppViewModel(store).screen.value shouldBe Screen.Pairing(notice = null)
        }

    @Test
    fun `a stored pairing opens the remote, navigation is state based`() =
        runTest {
            store.save(Pairing(address, "t".repeat(64)))
            val viewModel = AppViewModel(store)
            viewModel.screen.value shouldBe Screen.Paired(address, Destination.Remote)

            viewModel.open(Destination.Macros)
            viewModel.screen.value shouldBe Screen.Paired(address, Destination.Macros)

            viewModel.back()
            viewModel.screen.value shouldBe Screen.Paired(address, Destination.Remote)
        }

    @Test
    fun `401 clears the token and explains why on the pairing screen`() =
        runTest {
            store.save(Pairing(address, "t".repeat(64)))
            val viewModel = AppViewModel(store)
            viewModel.open(Destination.Settings)

            viewModel.onUnauthorized()

            store.pairing.value.shouldBeNull()
            viewModel.screen.value shouldBe Screen.Pairing(UiText.Res(R.string.notice_session_expired))
        }

    @Test
    fun `forgetting the projector goes back to pairing without notice`() =
        runTest {
            store.save(Pairing(address, "t".repeat(64)))
            val viewModel = AppViewModel(store)

            viewModel.forgetProjector()

            store.pairing.value.shouldBeNull()
            viewModel.screen.value shouldBe Screen.Pairing(notice = null)

            // Pairing again lands on the remote.
            store.save(Pairing(address, "u".repeat(64)))
            viewModel.screen.value shouldBe Screen.Paired(address, Destination.Remote)
        }

    @Test
    fun `the simplified remote is off by default and can be switched on`() =
        runTest {
            val viewModel = AppViewModel(store, UiPreferences.InMemory())
            viewModel.simpleMode.value shouldBe false
            viewModel.setSimpleMode(true)
            viewModel.simpleMode.value shouldBe true
        }

    @Test
    fun `the remote waits for the layout preference, so the full remote never flashes by`() =
        runTest {
            val stored = MutableSharedFlow<Boolean>()
            val slow =
                object : UiPreferences {
                    override val simpleMode = stored

                    override suspend fun setSimpleMode(enabled: Boolean) = stored.emit(enabled)

                    override val senderName = kotlinx.coroutines.flow.flowOf("")

                    override suspend fun setSenderName(name: String) = Unit
                }
            store.save(Pairing(address, "t".repeat(64)))
            val viewModel = AppViewModel(store, slow)
            viewModel.screen.value shouldBe Screen.Loading
            stored.emit(true)
            viewModel.simpleMode.value shouldBe true
            viewModel.screen.value shouldBe Screen.Paired(address, Destination.Remote)
        }
}
