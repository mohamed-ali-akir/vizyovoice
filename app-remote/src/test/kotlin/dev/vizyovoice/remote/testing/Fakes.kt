package dev.vizyovoice.remote.testing

import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.StatusDto
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.DiscoveredProjector
import dev.vizyovoice.remote.data.Pairing
import dev.vizyovoice.remote.data.PairingApi
import dev.vizyovoice.remote.data.PairingStore
import dev.vizyovoice.remote.data.ProjectorAddress
import dev.vizyovoice.remote.data.ProjectorApi
import dev.vizyovoice.remote.data.ProjectorDiscovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/** Replaces Dispatchers.Main (used by viewModelScope) with a test dispatcher; runTest shares its scheduler. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherExtension :
    BeforeEachCallback,
    AfterEachCallback {
    override fun beforeEach(context: ExtensionContext) {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    override fun afterEach(context: ExtensionContext) {
        Dispatchers.resetMain()
    }
}

class FakePairingStore(
    initial: Pairing? = null,
) : PairingStore {
    override val pairing = MutableStateFlow(initial)

    override suspend fun save(pairing: Pairing) {
        this.pairing.value = pairing
    }

    override suspend fun clear() {
        pairing.value = null
    }
}

class FakeDiscovery : ProjectorDiscovery {
    val results = MutableSharedFlow<List<DiscoveredProjector>>()
    var failure: Throwable? = null

    override fun discover(): Flow<List<DiscoveredProjector>> =
        flow {
            failure?.let { throw it }
            emitAll(results)
        }
}

class FakePairingApi : PairingApi {
    var result: ApiResult<String> = ApiResult.Success("t".repeat(64))
    val calls = mutableListOf<Triple<ProjectorAddress, String, String>>()

    override suspend fun pair(
        address: ProjectorAddress,
        pin: String,
        deviceName: String,
    ): ApiResult<String> {
        calls += Triple(address, pin, deviceName)
        return result
    }
}

class FakeProjectorApi : ProjectorApi {
    var feedbackResult: ApiResult<FeedbackDto> = ApiResult.Success(FeedbackDto(success = true, message = "OK"))
    var statusResult: ApiResult<StatusDto> = ApiResult.Success(StatusDto("0.1.0", 40, emptyList(), aiOnline = true))
    var macrosResult: ApiResult<List<MacroDto>> = ApiResult.Success(emptyList())
    var saveResult: ApiResult<MacroDto>? = null
    var deleteResult: ApiResult<Unit> = ApiResult.Success(Unit)

    val utterances = mutableListOf<String>()
    val commands = mutableListOf<CommandDto>()
    val saved = mutableListOf<MacroDto>()
    val deleted = mutableListOf<String>()
    var statusCalls = 0
    var eventConnections = 0
    val events = MutableSharedFlow<FeedbackDto>()

    override suspend fun sendUtterance(text: String): ApiResult<FeedbackDto> {
        utterances += text
        return feedbackResult
    }

    override suspend fun sendCommand(command: CommandDto): ApiResult<FeedbackDto> {
        commands += command
        return feedbackResult
    }

    override suspend fun status(): ApiResult<StatusDto> {
        statusCalls++
        return statusResult
    }

    override suspend fun macros(): ApiResult<List<MacroDto>> = macrosResult

    override suspend fun saveMacro(macro: MacroDto): ApiResult<MacroDto> {
        saved += macro
        return saveResult ?: ApiResult.Success(macro)
    }

    override suspend fun deleteMacro(name: String): ApiResult<Unit> {
        deleted += name
        return deleteResult
    }

    var routinesResult: ApiResult<List<dev.vizyovoice.contracts.RoutineDto>> = ApiResult.Success(emptyList())
    val savedRoutines = mutableListOf<dev.vizyovoice.contracts.RoutineDto>()
    var saveRoutineError: ApiError? = null
    val deletedRoutines = mutableListOf<String>()

    override suspend fun routines() = routinesResult

    override suspend fun saveRoutine(routine: dev.vizyovoice.contracts.RoutineDto): ApiResult<dev.vizyovoice.contracts.RoutineDto> {
        saveRoutineError?.let { return ApiResult.Failure(it) }
        savedRoutines += routine
        return ApiResult.Success(routine)
    }

    override suspend fun deleteRoutine(name: String): ApiResult<Unit> {
        deletedRoutines += name
        return ApiResult.Success(Unit)
    }

    var alerts =
        mutableMapOf("FAJR" to "DISCREET", "SHURUQ" to "OFF", "DHUHR" to "FULL", "ASR" to "FULL", "MAGHRIB" to "FULL", "ISHA" to "FULL")
    var alertsError: ApiError? = null

    var kidMode = dev.vizyovoice.contracts.KidModeDto(enabled = false, dailyMinutes = 60)

    override suspend fun kidMode(): ApiResult<dev.vizyovoice.contracts.KidModeDto> = ApiResult.Success(kidMode)

    override suspend fun saveKidMode(mode: dev.vizyovoice.contracts.KidModeDto): ApiResult<dev.vizyovoice.contracts.KidModeDto> {
        kidMode = mode.copy(usedToday = kidMode.usedToday)
        return ApiResult.Success(kidMode)
    }

    override suspend fun prayerAlerts(): ApiResult<dev.vizyovoice.contracts.PrayerAlertsDto> =
        alertsError?.let { ApiResult.Failure(it) } ?: ApiResult.Success(dev.vizyovoice.contracts.PrayerAlertsDto(alerts.toMap()))

    override suspend fun savePrayerAlert(
        prayer: String,
        mode: String,
    ): ApiResult<dev.vizyovoice.contracts.PrayerAlertsDto> {
        alertsError?.let { return ApiResult.Failure(it) }
        alerts[prayer] = mode
        return ApiResult.Success(dev.vizyovoice.contracts.PrayerAlertsDto(alerts.toMap()))
    }

    val sent = mutableListOf<String>()
    var sendResult: ApiResult<FeedbackDto> = ApiResult.Success(FeedbackDto(true, "Envoyé"))

    override suspend fun sendMessage(
        from: String,
        text: String,
    ): ApiResult<FeedbackDto> {
        sent += "message $from: $text"
        return sendResult
    }

    override suspend fun sendPhoto(
        from: String,
        caption: String?,
        jpeg: ByteArray,
    ): ApiResult<FeedbackDto> {
        sent += "photo $from: $caption (${jpeg.size} B)"
        return sendResult
    }

    override fun events(): Flow<FeedbackDto> =
        flow {
            eventConnections++
            emitAll(events)
        }

    companion object {
        val unreachable: ApiResult<Nothing> = ApiResult.Failure(ApiError.Unreachable)
    }
}
