package dev.vizyovoice.domain

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.PairedDevice
import dev.vizyovoice.domain.port.outbound.AppLauncherPort
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.FoundVideo
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import dev.vizyovoice.domain.port.outbound.MediaPort
import dev.vizyovoice.domain.port.outbound.OverlayPort
import dev.vizyovoice.domain.port.outbound.SearchResult
import dev.vizyovoice.domain.port.outbound.SecretGenerator
import dev.vizyovoice.domain.port.outbound.StoragePort
import dev.vizyovoice.domain.port.outbound.TimerPort
import dev.vizyovoice.domain.port.outbound.VideoFinderPort
import dev.vizyovoice.domain.port.outbound.VolumePort
import kotlinx.coroutines.yield

/** Records every device call in order, so tests can assert execution order across ports. */
class DeviceLog {
    val calls = mutableListOf<String>()
}

class FakeVolume(
    var current: Int = 50,
    private val log: DeviceLog = DeviceLog(),
    var ok: Boolean = true,
    /** When set, the device only has this many volume steps and rounds every level, like a real stream. */
    var steps: Int? = null,
) : VolumePort {
    override suspend fun level(): Int {
        val read = current
        yield() // suspend between read and write, as a real device would: without the executor mutex, callers interleave
        return read
    }

    override suspend fun setLevel(level: Int): Boolean {
        log.calls += "volume:$level"
        if (ok) current = steps?.let { Math.round(Math.round(level * it / 100f) * 100f / it) } ?: level
        return ok
    }
}

class FakeLauncher(
    var installed: Set<KnownApp> = setOf(KnownApp.YOUTUBE, KnownApp.NETFLIX),
    private val log: DeviceLog = DeviceLog(),
    var launchOk: Boolean = true,
    var searchResult: SearchResult = SearchResult.SEARCHED,
    var playOk: Boolean = true,
) : AppLauncherPort {
    override suspend fun installedApps(): Set<KnownApp> = installed

    override suspend fun launch(app: KnownApp): Boolean {
        log.calls += "launch:$app"
        return launchOk
    }

    override suspend fun search(
        app: KnownApp,
        query: String,
    ): SearchResult {
        log.calls += "search:$app:$query"
        return searchResult
    }

    override suspend fun playVideo(
        app: KnownApp,
        videoId: String,
    ): Boolean {
        log.calls += "play:$app:$videoId"
        return playOk
    }
}

class FakeVideoFinder(
    var found: FoundVideo? = null,
    private val log: DeviceLog = DeviceLog(),
    var crash: Boolean = false,
) : VideoFinderPort {
    override suspend fun find(
        query: String,
        latestFromChannel: Boolean,
    ): FoundVideo? {
        log.calls += "find:$query:${if (latestFromChannel) "latest" else "first"}"
        if (crash) error("network down")
        return found
    }

    var listed: List<FoundVideo> = emptyList()

    override suspend fun list(
        query: String,
        fromChannel: Boolean,
    ): List<FoundVideo> {
        log.calls += "list:$query:${if (fromChannel) "channel" else "search"}"
        if (crash) error("network down")
        return listed
    }
}

class FakeMedia(
    private val log: DeviceLog = DeviceLog(),
    var ok: Boolean = true,
    var seekOk: Boolean = true,
) : MediaPort {
    override suspend fun send(action: MediaAction): Boolean {
        log.calls += "media:$action"
        return ok
    }

    override suspend fun seekTo(positionMillis: Long): Boolean {
        log.calls += "seekTo:$positionMillis"
        return seekOk
    }

    override suspend fun seekBy(deltaMillis: Long): Boolean {
        log.calls += "seekBy:$deltaMillis"
        return seekOk
    }
}

class FakeTimer(
    private val log: DeviceLog = DeviceLog(),
) : TimerPort {
    override suspend fun schedule(minutes: Int): Boolean {
        log.calls += "timer:$minutes"
        return true
    }
}

class FakeOverlay : OverlayPort {
    val shown = mutableListOf<String>()

    override suspend fun show(text: String) {
        shown += text
    }
}

class FakeSpeech : dev.vizyovoice.domain.port.outbound.SpeechPort {
    val said = mutableListOf<String>()

    override fun say(text: String) {
        said += text
    }
}

class FakeScreen(
    var works: Boolean = true,
) : dev.vizyovoice.domain.port.outbound.ScreenPort {
    val shown = mutableListOf<String>()

    override suspend fun showMessage(
        from: String,
        text: String,
    ): Boolean {
        shown += "message $from: $text"
        return works
    }

    override suspend fun dismiss() {
        shown += "dismiss"
    }

    override suspend fun showPrayer(
        title: String,
        detail: String,
    ): Boolean {
        shown += "prayer $title: $detail"
        return works
    }

    override suspend fun showPhoto(
        from: String,
        caption: String?,
        image: ByteArray,
    ): Boolean {
        if (!works) error("decoder crashed")
        shown += "photo $from: $caption (${image.size} B)"
        return true
    }
}

class InMemoryStorage : StoragePort {
    var failReads = 0
    var failWrites = false

    val macroMap = linkedMapOf<String, Macro>()
    val devices = mutableListOf<PairedDevice>()

    override suspend fun macros(): List<Macro> = macroMap.values.toList()

    override suspend fun saveMacro(macro: Macro) {
        check(!failWrites) { "disk full" }
        macroMap[macro.name] = macro
    }

    override suspend fun deleteMacro(name: String): Boolean = macroMap.remove(name) != null

    val routineMap = linkedMapOf<String, dev.vizyovoice.domain.model.Routine>()

    override suspend fun routines(): List<dev.vizyovoice.domain.model.Routine> = routineMap.values.toList()

    override suspend fun saveRoutine(routine: dev.vizyovoice.domain.model.Routine) {
        check(!failWrites) { "disk full" }
        routineMap[routine.name] = routine
    }

    override suspend fun deleteRoutine(name: String): Boolean = routineMap.remove(name) != null

    var alerts =
        dev.vizyovoice.domain.model
            .PrayerAlerts()

    override suspend fun prayerAlerts(): dev.vizyovoice.domain.model.PrayerAlerts = alerts

    override suspend fun savePrayerAlerts(alerts: dev.vizyovoice.domain.model.PrayerAlerts) {
        check(!failWrites) { "disk full" }
        this.alerts = alerts
    }

    override suspend fun pairedDevices(): List<PairedDevice> {
        if (failReads > 0) {
            failReads--
            error("io error")
        }
        return devices.toList()
    }

    override suspend fun savePairedDevice(device: PairedDevice) {
        check(!failWrites) { "disk full" }
        devices += device
    }
}

class FakeClock(
    var now: Long = 1_000_000L,
) : Clock {
    override fun nowMillis(): Long = now
}

class FixedSecrets(
    var pin: String = "123456",
    var token: String = "a".repeat(64),
) : SecretGenerator {
    override fun pin(length: Int): String = pin

    override fun token(bytes: Int): String = token
}

class FakeInterpreter(
    var answer: Interpretation,
    var online: Boolean = true,
) : InterpreterPort {
    var calls = 0

    override suspend fun interpret(
        text: String,
        available: AvailableActions,
    ): Interpretation {
        calls++
        return answer
    }

    override suspend fun isOnline(): Boolean = online
}

val allApps = AvailableActions(KnownApp.entries.toSet(), setOf("mode film"))

class FakeRecitation : dev.vizyovoice.domain.port.outbound.RecitationPort {
    var playing: Pair<Int, Int>? = null
    var ok = true

    override suspend fun recite(
        surah: dev.vizyovoice.domain.model.Surah,
        fromAyah: Int,
    ): Boolean {
        if (ok) playing = surah.number to fromAyah
        return ok
    }

    override suspend fun stop(): Boolean = (playing != null).also { playing = null }
}

class FakeVideoGrid : dev.vizyovoice.domain.port.outbound.VideoGridPort {
    var page: dev.vizyovoice.domain.port.outbound.VideoPage? = null
    var works = true

    override suspend fun show(page: dev.vizyovoice.domain.port.outbound.VideoPage): Boolean {
        if (works) this.page = page
        return works
    }

    override suspend fun close() {
        page = null
    }

    override suspend fun isShowing(): Boolean = page != null
}
