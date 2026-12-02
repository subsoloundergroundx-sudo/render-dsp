package com.example.project

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppState
import com.example.preset.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

class ProjectViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProjectRepository = ProjectRepository(
        AppDatabase.getDatabase(application).projectDao()
    )

    val projects: StateFlow<List<ProjectEntity>> = repository.allProjects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _currentProjectName = MutableStateFlow("New Session")
    val currentProjectName: StateFlow<String> = _currentProjectName.asStateFlow()

    private val _currentAudioFilePath = MutableStateFlow<String?>(null)
    val currentAudioFilePath: StateFlow<String?> = _currentAudioFilePath.asStateFlow()

    private val _activeProjectId = MutableStateFlow<Long?>(null)
    val activeProjectId: StateFlow<Long?> = _activeProjectId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun setAudioFilePath(path: String?) {
        _currentAudioFilePath.value = path
    }

    /**
     * Saves the current mastering project on a background thread with data validation.
     */
    fun saveCurrentProject(projectName: String, asNew: Boolean = false, onSuccess: (Long) -> Unit = {}) {
        val nameToUse = projectName.trim().ifEmpty { "Mastering Session" }
        _isSaving.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val chainArr = JSONArray()
                for (id in AppState.chainOrder) {
                    chainArr.put(id)
                }
                val chainJson = chainArr.toString()
                val paramJson = ProjectSerializer.serializeCurrentState()

                val targetId = if (asNew) 0L else (_activeProjectId.value ?: 0L)
                val project = ProjectEntity(
                    id = targetId,
                    name = nameToUse,
                    dateTime = System.currentTimeMillis(),
                    audioFilePath = _currentAudioFilePath.value,
                    audioFileName = AppState.lastImportedTrackName,
                    pluginChainJson = chainJson,
                    parameterStateJson = paramJson,
                    sampleRate = AppState.sourceSampleRate,
                    channels = AppState.sourceChannels
                )

                if (!project.isValid()) {
                    withContext(Dispatchers.Main) {
                        _statusMessage.value = "Erro: Dados do projeto inválidos ou corrompidos."
                        _isSaving.value = false
                    }
                    return@launch
                }

                val savedId = repository.saveProject(project)
                withContext(Dispatchers.Main) {
                    _activeProjectId.value = savedId
                    _currentProjectName.value = nameToUse
                    _statusMessage.value = "✓ Projeto '$nameToUse' salvo com sucesso!"
                    _isSaving.value = false
                    onSuccess(savedId)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _statusMessage.value = "Erro ao salvar projeto: ${e.localizedMessage}"
                    _isSaving.value = false
                }
            }
        }
    }

    /**
     * Loads a project safely, validating all data before applying to DSP engine and UI state.
     */
    fun loadProject(project: ProjectEntity, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!project.isValid()) {
                    withContext(Dispatchers.Main) {
                        _statusMessage.value = "Erro: Projeto corrompido não pôde ser carregado."
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    com.example.DspNative.clearAudio()
                    ProjectSerializer.restoreState(project.pluginChainJson, project.parameterStateJson)
                    _activeProjectId.value = project.id
                    _currentProjectName.value = project.name
                    _currentAudioFilePath.value = project.audioFilePath
                    AppState.lastImportedTrackName = project.audioFileName
                    project.audioFilePath?.let { audioPath ->
                        if (audioPath.isNotBlank() && java.io.File(audioPath).exists()) {
                            com.example.DspNative.loadAudioFile(audioPath)
                        }
                    }
                    _statusMessage.value = "Projeto '${project.name}' carregado com sucesso!"
                    onComplete()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _statusMessage.value = "Erro ao carregar projeto: ${e.localizedMessage}"
                }
            }
        }
    }

    /**
     * Deletes a project safely from the Room database.
     */
    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteProject(project)
                withContext(Dispatchers.Main) {
                    if (_activeProjectId.value == project.id) {
                        _activeProjectId.value = null
                        _currentProjectName.value = "New Session"
                    }
                    _statusMessage.value = "Projeto excluído com sucesso."
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _statusMessage.value = "Erro ao excluir: ${e.localizedMessage}"
                }
            }
        }
    }

    /**
     * Resets to a clean, empty master chain session with zero audio processing.
     */
    fun createNewCleanProject() {
        com.example.DspNative.clearAudio()
        ProjectSerializer.resetToCleanState()
        _activeProjectId.value = null
        _currentProjectName.value = "New Clean Session"
        _currentAudioFilePath.value = null
        AppState.lastImportedTrackName = ""
        _statusMessage.value = "Nova sessão vazia inicializada."
    }
}
