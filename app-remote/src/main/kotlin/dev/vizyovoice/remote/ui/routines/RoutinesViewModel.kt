package dev.vizyovoice.remote.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.KidModeDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.ProjectorApi
import dev.vizyovoice.remote.ui.UiText
import dev.vizyovoice.remote.ui.toUiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek

/** What a routine does: say a sentence to the room, or run a stored macro. */
enum class RoutineKind { MESSAGE, MACRO }

data class RoutineEditorState(
    val kind: RoutineKind = RoutineKind.MESSAGE,
    val message: String = "",
    val macro: String? = null,
    val minuteOfDay: Int = DEFAULT_MINUTE,
    /** Empty = every day. */
    val days: Set<DayOfWeek> = emptySet(),
    val saving: Boolean = false,
    val error: UiText? = null,
)

data class RoutinesUiState(
    val loading: Boolean = true,
    val routines: List<RoutineDto> = emptyList(),
    /** Stored macros, offered to plan one. */
    val macros: List<String> = emptyList(),
    val error: UiText? = null,
    val editor: RoutineEditorState? = null,
    /** Alert mode per prayer ("FAJR" to "DISCREET"); empty when the projector could not tell. */
    val alerts: Map<String, String> = emptyMap(),
    /** Null when the projector is too old to have a kid mode: the card is hidden. */
    val kidMode: KidModeDto? = null,
)

/** Routines: planned macros and spoken reminders, run by the projector at a fixed time. */
class RoutinesViewModel(
    private val api: ProjectorApi,
    private val onUnauthorized: () -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(RoutinesUiState())
    private val kidSaves = Mutex()
    val state: StateFlow<RoutinesUiState> = _state.asStateFlow()

    fun refresh() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val macros =
                (api.macros() as? ApiResult.Success)
                    ?.value
                    ?.map { it.name }
                    ?.sorted()
                    .orEmpty()
            // Optional: an older projector without prayer alerts simply hides the card.
            val alerts = (api.prayerAlerts() as? ApiResult.Success)?.value?.modes.orEmpty()
            val kidMode = (api.kidMode() as? ApiResult.Success)?.value
            _state.update { it.copy(alerts = alerts, kidMode = kidMode) }
            when (val result = api.routines()) {
                is ApiResult.Success -> {
                    _state.update { it.copy(loading = false, routines = result.value.sortedBy(RoutineDto::minuteOfDay), macros = macros) }
                }

                is ApiResult.Failure -> {
                    _state.update { it.copy(loading = false) }
                    fail(result.error)
                }
            }
        }
    }

    fun delete(name: String) {
        viewModelScope.launch {
            when (val result = api.deleteRoutine(name)) {
                is ApiResult.Success -> _state.update { it.copy(routines = it.routines.filterNot { r -> r.name == name }) }
                is ApiResult.Failure -> fail(result.error)
            }
        }
    }

    fun setAlert(
        prayer: String,
        mode: String,
    ) {
        viewModelScope.launch {
            when (val result = api.savePrayerAlert(prayer, mode)) {
                is ApiResult.Success -> _state.update { it.copy(alerts = result.value.modes) }
                is ApiResult.Failure -> fail(result.error)
            }
        }
    }

    /** Sends the whole kid mode with [change] applied; the screen shows what the projector kept. */
    fun changeKidMode(change: KidModeDto.() -> KidModeDto) {
        viewModelScope.launch {
            // One save at a time, each from the previous answer: two quick "+15" make +30, not +15.
            kidSaves.withLock {
                val current = _state.value.kidMode ?: return@withLock
                when (val result = api.saveKidMode(current.change())) {
                    is ApiResult.Success -> _state.update { it.copy(kidMode = result.value) }
                    is ApiResult.Failure -> fail(result.error)
                }
            }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    fun openEditor() = _state.update { it.copy(editor = RoutineEditorState(macro = it.macros.firstOrNull())) }

    fun closeEditor() = _state.update { it.copy(editor = null) }

    /** Any change by the user clears the previous error. */
    fun edit(change: RoutineEditorState.() -> RoutineEditorState) =
        _state.update { state -> state.copy(editor = state.editor?.change()?.copy(error = null)) }

    fun toggleDay(day: DayOfWeek) = edit { copy(days = if (day in days) days - day else days + day) }

    fun save() {
        val editor = _state.value.editor ?: return
        if (editor.saving) return
        val routine = editor.toDto()
        if (routine == null) {
            val missing = if (editor.kind == RoutineKind.MESSAGE) R.string.share_text_missing else R.string.routine_macro_missing
            _state.update { it.copy(editor = editor.copy(error = UiText.Res(missing))) }
            return
        }
        _state.update { it.copy(editor = editor.copy(saving = true, error = null)) }
        viewModelScope.launch {
            when (val result = api.saveRoutine(routine)) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        val others = state.routines.filterNot { it.name == result.value.name }
                        state.copy(editor = null, routines = (others + result.value).sortedBy(RoutineDto::minuteOfDay))
                    }
                }

                is ApiResult.Failure -> {
                    if (result.error.isSessionLost()) onUnauthorized()
                    _state.update { it.copy(editor = it.editor?.copy(saving = false, error = result.error.toUiText())) }
                }
            }
        }
    }

    private fun fail(error: ApiError) {
        if (error.isSessionLost()) onUnauthorized()
        _state.update { it.copy(error = error.toUiText()) }
    }

    private fun ApiError.isSessionLost() = this == ApiError.Unauthorized || this == ApiError.NotPaired
}

/**
 * The routine to send, named after what it does ("18:30 Sortir le linge"); null when incomplete. The name is the
 * routine's key on the projector, so a routine with chosen days or a long text gets a short hash of its whole content:
 * two different routines never share a name and silently replace each other.
 */
internal fun RoutineEditorState.toDto(): RoutineDto? {
    val command =
        when (kind) {
            RoutineKind.MESSAGE -> message.trim().takeIf { it.isNotEmpty() }?.let { CommandDto.Announce(it) }
            RoutineKind.MACRO -> macro?.let { CommandDto.RunMacro(it) }
        } ?: return null
    val what = (command as? CommandDto.Announce)?.text ?: (command as CommandDto.RunMacro).name
    val dayNames = days.sorted().map { it.name }
    val base = "${clockText(minuteOfDay)} $what"
    val name =
        if (dayNames.isEmpty() && base.length <= MAX_NAME) {
            base
        } else {
            val hash = "%04x".format("$minuteOfDay|$dayNames|$kind|$what".hashCode() and HASH_MASK)
            "${base.take(MAX_NAME - HASH_SUFFIX).trimEnd()} #$hash"
        }
    return RoutineDto(name, minuteOfDay, listOf(command), dayNames)
}

/** 1110 → "18:30". */
internal fun clockText(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR)

private const val MAX_NAME = 40
private const val HASH_MASK = 0xFFFF
private const val HASH_SUFFIX = 6
private const val MINUTES_PER_HOUR = 60
private const val DEFAULT_MINUTE = 20 * MINUTES_PER_HOUR
