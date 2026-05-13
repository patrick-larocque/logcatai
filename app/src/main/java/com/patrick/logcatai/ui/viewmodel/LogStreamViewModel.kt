package com.patrick.logcatai.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patrick.logcatai.data.model.LogEntry
import com.patrick.logcatai.data.model.LogPriority
import com.patrick.logcatai.data.repository.LogcatRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class LogStreamUiState(
    val logs: List<LogEntry> = emptyList(),
    val filterPriority: LogPriority = LogPriority.VERBOSE,
    val filterTag: String = "",
    val filterPackage: String = "",
    val filterSearch: String = "",
    val isRegexSearch: Boolean = false,
    val isCompactView: Boolean = false,
    val isRecording: Boolean = false,
    val selectedLog: LogEntry? = null,
)

class LogStreamViewModel(
    private val repository: LogcatRepository = LogcatRepository(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(LogStreamUiState())
    val uiState: StateFlow<LogStreamUiState> = _uiState.asStateFlow()

    private val allLogs = MutableStateFlow<List<LogEntry>>(emptyList())
    private val recordedLogs = mutableListOf<LogEntry>()

    init {
        startStreaming()

        // Handle filtering
        combine(
            allLogs,
            _uiState,
        ) { logs, state ->
            val priority = state.filterPriority
            val tag = state.filterTag
            val packageName = state.filterPackage
            val search = state.filterSearch
            val isRegex = state.isRegexSearch

            val searchRegex =
                if (search.isNotEmpty()) {
                    try {
                        if (isRegex) {
                            Regex(search, RegexOption.IGNORE_CASE)
                        } else {
                            Regex(Regex.escape(search), RegexOption.IGNORE_CASE)
                        }
                    } catch (_: Exception) {
                        // Invalid regex: keep filter active but match nothing so the list
                        // visibly collapses instead of silently showing all logs.
                        Regex("(?!)")
                    }
                } else {
                    null
                }

            logs.filter { log ->
                val matchesPriority = log.priority.severity >= priority.severity
                val matchesTag = tag.isEmpty() || log.tag.contains(tag, ignoreCase = true)
                val matchesPackage = packageName.isEmpty() || log.packageName.contains(packageName, ignoreCase = true)
                val matchesSearch =
                    searchRegex == null ||
                        log.message.contains(searchRegex) || log.tag.contains(searchRegex)

                matchesPriority && matchesTag && matchesPackage && matchesSearch
            }
        }.onEach { filteredLogs ->
            _uiState.update { it.copy(logs = filteredLogs) }
        }.launchIn(viewModelScope)
    }

    private fun startStreaming() {
        viewModelScope.launch {
            repository
                .streamLogs()
                .onStart { android.util.Log.d("LogStreamViewModel", "Starting log stream") }
                .catch { e -> android.util.Log.e("LogStreamViewModel", "Error in log stream", e) }
                .collect { entry ->
                    allLogs.update { (it + entry).takeLast(2000) }
                    if (_uiState.value.isRecording) {
                        recordedLogs.add(entry)
                    }
                }
        }
    }

    fun toggleRecording() {
        _uiState.update {
            val newIsRecording = !it.isRecording
            if (newIsRecording) {
                recordedLogs.clear()
            }
            it.copy(isRecording = newIsRecording)
        }
    }

    fun getRecordedLogsText(): String = recordedLogs.joinToString("\n") { it.originalLine }

    fun getAllLogsText(): String = allLogs.value.joinToString("\n") { it.originalLine }

    fun updatePriorityFilter(priority: LogPriority) {
        _uiState.update { it.copy(filterPriority = priority) }
    }

    fun updateTagFilter(tag: String) {
        _uiState.update { it.copy(filterTag = tag) }
    }

    fun updatePackageFilter(packageName: String) {
        _uiState.update { it.copy(filterPackage = packageName) }
    }

    fun updateSearchFilter(search: String) {
        _uiState.update { it.copy(filterSearch = search) }
    }

    fun toggleRegexSearch() {
        _uiState.update { it.copy(isRegexSearch = !it.isRegexSearch) }
    }

    fun toggleCompactView() {
        _uiState.update { it.copy(isCompactView = !it.isCompactView) }
    }

    fun clearLogs() {
        allLogs.value = emptyList()
        recordedLogs.clear()
        _uiState.update { it.copy(selectedLog = null) }
        repository.clearLogs()
    }

    fun selectLog(log: LogEntry?) {
        _uiState.update { it.copy(selectedLog = log) }
    }
}
