package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentReminder
import com.example.data.GravityDeskRepository
import com.example.data.PromptEnhanceMode
import com.example.data.PromptHistoryEntry
import com.example.data.PromptTemplate
import com.example.data.TemplateCategory
import com.example.data.Workspace
import com.example.data.WorkspaceMode
import com.example.data.WorkspaceStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

class CompanionViewModel(
    private val repository: GravityDeskRepository
) : ViewModel() {

    val workspacesState: StateFlow<DataUiState<List<Workspace>>> =
        repository.observeWorkspaces()
            .toUiState("No se pudieron cargar los workspaces.")

    val templatesState: StateFlow<DataUiState<List<PromptTemplate>>> =
        repository.observeTemplates()
            .toUiState("No se pudieron cargar las plantillas.")

    val promptHistoryState: StateFlow<DataUiState<List<PromptHistoryEntry>>> =
        repository.observePromptHistory()
            .toUiState("No se pudo cargar el historial de prompts.")

    val remindersState: StateFlow<DataUiState<List<AgentReminder>>> =
        repository.observeReminders()
            .toUiState("No se pudieron cargar los recordatorios.")

    private val _selectedWorkspaceId = MutableStateFlow<String?>(null)
    val selectedWorkspaceId: StateFlow<String?> = _selectedWorkspaceId.asStateFlow()

    private val _keepScreenAwake = MutableStateFlow(false)
    val keepScreenAwake: StateFlow<Boolean> = _keepScreenAwake.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun selectWorkspace(workspaceId: String?) {
        _selectedWorkspaceId.value = workspaceId
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        _keepScreenAwake.value = enabled
    }

    fun saveWorkspace(
        existingId: String?,
        name: String,
        machineLabel: String,
        mode: WorkspaceMode,
        sessionUrl: String,
        branchOrNotes: String,
        status: WorkspaceStatus,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveWorkspace(
                existingId = existingId,
                name = name,
                machineLabel = machineLabel,
                mode = mode,
                sessionUrl = sessionUrl,
                branchOrNotes = branchOrNotes,
                status = status
            )
            result.onSuccess {
                _events.tryEmit(if (existingId == null) "Workspace guardado" else "Workspace actualizado")
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Error al guardar el workspace.")
            }
        }
    }

    fun updateWorkspaceStatus(workspaceId: String, status: WorkspaceStatus) {
        viewModelScope.launch {
            repository.updateWorkspaceStatus(workspaceId, status)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo actualizar el estado.")
                }
        }
    }

    fun deleteWorkspace(workspaceId: String) {
        viewModelScope.launch {
            repository.deleteWorkspace(workspaceId)
                .onSuccess { _events.tryEmit("Workspace eliminado") }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo eliminar el workspace.")
                }
        }
    }

    fun saveTemplate(
        existingId: String?,
        title: String,
        category: TemplateCategory,
        slashCommand: String,
        body: String,
        favorite: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveTemplate(
                existingId = existingId,
                title = title,
                category = category,
                slashCommand = slashCommand,
                body = body,
                favorite = favorite
            )
            result.onSuccess {
                _events.tryEmit(if (existingId == null) "Plantilla creada" else "Plantilla actualizada")
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Error al guardar la plantilla.")
            }
        }
    }

    fun toggleTemplateFavorite(templateId: String, favorite: Boolean) {
        viewModelScope.launch {
            repository.toggleTemplateFavorite(templateId, favorite)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo actualizar favorito.")
                }
        }
    }

    fun recordTemplateUse(templateId: String) {
        viewModelScope.launch {
            repository.incrementTemplateUsage(templateId)
        }
    }

    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteTemplate(templateId)
                .onSuccess { _events.tryEmit("Plantilla eliminada") }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo eliminar la plantilla.")
                }
        }
    }

    fun seedStarterTemplates() {
        viewModelScope.launch {
            repository.seedStarterTemplates()
                .onSuccess { _events.tryEmit("Paquete inicial de plantillas cargado") }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Error al cargar plantillas iniciales.")
                }
        }
    }

    fun savePromptHistory(
        rawInput: String,
        enhancedPrompt: String,
        mode: PromptEnhanceMode,
        workspaceName: String
    ) {
        viewModelScope.launch {
            repository.addPromptHistory(rawInput, enhancedPrompt, mode, workspaceName)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo guardar en el historial.")
                }
        }
    }

    fun deletePromptHistory(entryId: String) {
        viewModelScope.launch {
            repository.deletePromptHistory(entryId)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo eliminar del historial.")
                }
        }
    }

    fun createReminder(
        title: String,
        workspaceName: String,
        sessionUrl: String,
        durationMinutes: Int,
        onScheduled: (reminderId: String, targetEpochMillis: Long) -> Unit
    ) {
        viewModelScope.launch {
            val targetMillis = System.currentTimeMillis() + durationMinutes * 60_000L
            repository.createReminder(
                title = title,
                workspaceName = workspaceName,
                sessionUrl = sessionUrl,
                durationMinutes = durationMinutes,
                targetEpochMillis = targetMillis
            ).onSuccess { createdId ->
                onScheduled(createdId, targetMillis)
                _events.tryEmit("Recordatorio programado ($durationMinutes min)")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Error al crear recordatorio.")
            }
        }
    }

    fun setReminderCompleted(
        reminderId: String,
        completed: Boolean,
        onCompletedChanged: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.setReminderCompleted(reminderId, completed)
                .onSuccess { onCompletedChanged() }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Error al actualizar recordatorio.")
                }
        }
    }

    fun rescheduleReminder(
        reminderId: String,
        durationMinutes: Int,
        onRescheduled: (targetEpochMillis: Long) -> Unit
    ) {
        viewModelScope.launch {
            val targetMillis = System.currentTimeMillis() + durationMinutes * 60_000L
            repository.rescheduleReminder(reminderId, durationMinutes, targetMillis)
                .onSuccess {
                    onRescheduled(targetMillis)
                    _events.tryEmit("Recordatorio reiniciado ($durationMinutes min)")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo reprogramar el recordatorio.")
                }
        }
    }

    fun deleteReminder(reminderId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
                .onSuccess {
                    onDeleted()
                    _events.tryEmit("Recordatorio eliminado")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "No se pudo eliminar el recordatorio.")
                }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): StateFlow<DataUiState<T>> =
        this.map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(DataUiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = DataUiState.Loading
            )
}
