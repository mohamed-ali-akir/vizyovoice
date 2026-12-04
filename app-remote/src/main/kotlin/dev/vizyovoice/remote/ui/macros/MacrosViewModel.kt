package dev.vizyovoice.remote.ui.macros

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.remote.R
import dev.vizyovoice.remote.data.ApiError
import dev.vizyovoice.remote.data.ApiResult
import dev.vizyovoice.remote.data.ProjectorApi
import dev.vizyovoice.remote.ui.UiText
import dev.vizyovoice.remote.ui.isRetryable
import dev.vizyovoice.remote.ui.toUiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Same bounds as the domain (Limits): checked here only to guide the user, the server decides. */
const val MAX_MACRO_NAME_LENGTH = 40
const val MAX_COMMANDS_PER_MACRO = 10

data class MacroEditorState(
    val name: String = "",
    val commands: List<CommandDto> = emptyList(),
    val saving: Boolean = false,
    val error: UiText? = null,
) {
    val canAddCommand: Boolean get() = commands.size < MAX_COMMANDS_PER_MACRO
}

data class MacrosUiState(
    val macros: List<MacroDto> = emptyList(),
    val loading: Boolean = false,
    val error: UiText? = null,
    val canRetry: Boolean = false,
    val editor: MacroEditorState? = null,
    /** Name of the macro waiting for a delete confirmation. */
    val pendingDelete: String? = null,
)

class MacrosViewModel(
    private val api: ProjectorApi,
    private val onUnauthorized: () -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(MacrosUiState())
    val state: StateFlow<MacrosUiState> = _state.asStateFlow()

    fun refresh() {
        _state.update { it.copy(loading = true, error = null, canRetry = false) }
        viewModelScope.launch {
            when (val result = api.macros()) {
                is ApiResult.Success -> {
                    _state.update { it.copy(loading = false, macros = result.value.sortedBy { m -> m.name }) }
                }

                is ApiResult.Failure -> {
                    _state.update { it.copy(loading = false) }
                    fail(result.error)
                }
            }
        }
    }

    fun requestDelete(name: String) {
        _state.update { it.copy(pendingDelete = name) }
    }

    fun cancelDelete() {
        _state.update { it.copy(pendingDelete = null) }
    }

    fun confirmDelete() {
        val name = _state.value.pendingDelete ?: return
        _state.update { it.copy(pendingDelete = null, error = null) }
        viewModelScope.launch {
            when (val result = api.deleteMacro(name)) {
                is ApiResult.Success -> _state.update { it.copy(macros = it.macros.filterNot { m -> m.name == name }) }
                is ApiResult.Failure -> fail(result.error)
            }
        }
    }

    fun openEditor() {
        _state.update { it.copy(editor = MacroEditorState()) }
    }

    fun closeEditor() {
        _state.update { it.copy(editor = null) }
    }

    fun onNameChange(name: String) {
        updateEditor { it.copy(name = name.take(MAX_MACRO_NAME_LENGTH), error = null) }
    }

    fun addCommand(command: CommandDto) {
        updateEditor { if (it.canAddCommand) it.copy(commands = it.commands + command, error = null) else it }
    }

    fun removeCommand(index: Int) {
        updateEditor { editor -> editor.copy(commands = editor.commands.filterIndexed { i, _ -> i != index }) }
    }

    fun save() {
        val editor = _state.value.editor ?: return
        val name = editor.name.trim()
        val localError =
            when {
                name.isEmpty() -> UiText.Res(R.string.macro_error_name)
                editor.commands.isEmpty() -> UiText.Res(R.string.macro_error_empty)
                else -> null
            }
        if (localError != null) {
            updateEditor { it.copy(error = localError) }
            return
        }
        updateEditor { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val result = api.saveMacro(MacroDto(name, editor.commands))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(editor = null) }
                    refresh()
                }

                is ApiResult.Failure -> {
                    if (result.error == ApiError.Unauthorized || result.error == ApiError.NotPaired) {
                        onUnauthorized()
                    } else {
                        updateEditor { it.copy(saving = false, error = result.error.toUiText()) }
                    }
                }
            }
        }
    }

    private fun updateEditor(transform: (MacroEditorState) -> MacroEditorState) {
        _state.update { state -> state.editor?.let { state.copy(editor = transform(it)) } ?: state }
    }

    private fun fail(error: ApiError) {
        if (error == ApiError.Unauthorized || error == ApiError.NotPaired) {
            onUnauthorized()
            return
        }
        _state.update { it.copy(error = error.toUiText(), canRetry = error.isRetryable) }
    }
}
