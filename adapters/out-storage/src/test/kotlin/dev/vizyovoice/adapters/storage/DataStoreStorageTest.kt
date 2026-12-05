package dev.vizyovoice.adapters.storage

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vizyovoice.domain.model.AlertMode
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerAlerts
import dev.vizyovoice.domain.model.Routine
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DataStoreStorageTest {
    @TempDir
    lateinit var dir: File

    private val scopes = mutableListOf<CoroutineScope>()

    private fun open(name: String = "hub.preferences_pb"): DataStoreStorage {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }
        return DataStoreStorage.create(File(dir, name), scope)
    }

    @AfterEach
    fun close() = scopes.forEach { it.cancel() }

    private val film =
        Macro(
            "mode film",
            listOf(
                Command.SetVolume(30),
                Command.AdjustVolume(-5),
                Command.LaunchApp(KnownApp.NETFLIX),
                Command.Search(KnownApp.YOUTUBE, "bande annonce"),
                Command.Media(MediaAction.PLAY),
                Command.SleepTimer(90),
                Command.ShowMessage("Bon film"),
            ),
        )

    @Test
    fun `macros round-trip, replace by name and delete`(): Unit =
        runBlocking {
            val storage = open()
            storage.macros().shouldBeEmpty()
            storage.saveMacro(film)
            storage.saveMacro(Macro("zen", listOf(Command.RunMacro("mode film"))))
            storage.saveMacro(film.copy(commands = listOf(Command.SetVolume(10))))
            storage.macros().map { it.name } shouldContainExactly listOf("zen", "mode film")
            storage.macros().last().commands shouldContainExactly listOf(Command.SetVolume(10))
            storage.deleteMacro("zen") shouldBe true
            storage.deleteMacro("zen") shouldBe false
        }

    @Test
    fun `every command type survives a restart`() {
        runBlocking { open("a.preferences_pb").saveMacro(film) }
        close()
        scopes.clear()
        runBlocking { open("a.preferences_pb").macros() shouldContainExactly listOf(film) }
    }

    @Test
    fun `paired devices are appended`(): Unit =
        runBlocking {
            val storage = open()
            storage.savePairedDevice(PairedDevice("Pixel", "h1", 1))
            storage.savePairedDevice(PairedDevice("Tablette", "h2", 2))
            storage.pairedDevices().map { it.tokenHash } shouldContainExactly listOf("h1", "h2")
        }

    @Test
    fun `settings have defaults and can be changed`(): Unit =
        runBlocking {
            val storage = open()
            storage.settings.first() shouldBe HubSettings()
            storage.saveSettings(HubSettings("http://10.0.0.2:11434", "qwen3.5:4b"))
            storage.settings.first().model shouldBe "qwen3.5:4b"
        }

    @Test
    fun `a corrupted file is replaced by an empty one instead of bricking the hub`(): Unit =
        runBlocking {
            File(dir, "bad.preferences_pb").writeBytes(byteArrayOf(0x7f, 0x01, 0x02, 0x03, 0x04))
            val storage = open("bad.preferences_pb")
            storage.macros().shouldBeEmpty()
            storage.settings.first() shouldBe HubSettings()
            storage.saveMacro(film)
            storage.macros() shouldContainExactly listOf(film)
        }

    @Test
    fun `unreadable settings fall back to the defaults`(): Unit =
        runBlocking {
            // A directory in place of the file: every read fails with an I/O error.
            File(dir, "dir.preferences_pb").mkdirs()
            open("dir.preferences_pb").settings.first() shouldBe HubSettings()
        }

    @Test
    fun `a list that cannot be decoded is never overwritten`(): Unit =
        runBlocking {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }
            val store = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "raw.preferences_pb") }
            val key = stringPreferencesKey("macros")
            val raw = """[{"name":"zen","commands":[{"type":"set_volume","level":10}]},{"name":"futur","commands":[{"type":"teleport"}]}]"""
            store.edit { it[key] = raw }
            val storage = DataStoreStorage(store)
            shouldThrow<IllegalStateException> { storage.saveMacro(film) }
            shouldThrow<IllegalStateException> { storage.deleteMacro("zen") }
            store.data.first()[key] shouldBe raw
        }

    @Test
    fun `unknown apps written by a future version drop the macro instead of crashing`() {
        StoredMacro("x", listOf(StoredCommand.LaunchApp("PLEX"))).toDomain() shouldBe null
        StoredCommand.Media("REWIND").toDomain() shouldBe null
    }

    @Test
    fun `prayer alerts survive a restart, defaults fill the rest, a recitation survives in a routine`(): Unit =
        runBlocking {
            open("alerts.preferences_pb").let { storage ->
                storage.prayerAlerts() shouldBe PrayerAlerts()
                storage.savePrayerAlerts(PrayerAlerts(mapOf(Prayer.FAJR to AlertMode.OFF, Prayer.SHURUQ to AlertMode.DISCREET)))
                storage.saveRoutine(Routine("coran vendredi", 9 * 60, listOf(Command.Recite(18, 5))))
            }
            scopes.forEach { it.cancel() }
            val reopened = open("alerts.preferences_pb")
            val alerts = reopened.prayerAlerts()
            alerts.mode(Prayer.FAJR) shouldBe AlertMode.OFF
            alerts.mode(Prayer.SHURUQ) shouldBe AlertMode.DISCREET
            alerts.mode(Prayer.MAGHRIB) shouldBe AlertMode.FULL
            reopened.routines().single().commands shouldBe listOf(Command.Recite(18, 5))
        }
}
