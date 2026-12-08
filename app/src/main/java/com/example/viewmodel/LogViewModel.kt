package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.LogItem
import com.example.data.model.LogLevel
import com.example.data.repository.LogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class LogViewModel(
    application: Application
) : AndroidViewModel(application) {

    init {
        LogRepository.init(application)
    }

    val allLogs: StateFlow<List<LogItem>> = LogRepository.logs
    val fileLoggingEnabled: StateFlow<Boolean> = LogRepository.fileLoggingEnabled

    private val _selectedLevel = MutableStateFlow<LogLevel?>(null)
    val selectedLevel: StateFlow<LogLevel?> = _selectedLevel.asStateFlow()

    private val _autoScrollEnabled = MutableStateFlow(true)
    val autoScrollEnabled: StateFlow<Boolean> = _autoScrollEnabled.asStateFlow()

    val filteredLogs: StateFlow<List<LogItem>> = combine(
        LogRepository.logs,
        _selectedLevel
    ) { logs, levelFilter ->
        if (levelFilter == null) {
            logs
        } else {
            logs.filter { it.level == levelFilter }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LogRepository.logs.value
    )

    fun setLevelFilter(level: LogLevel?) {
        _selectedLevel.value = level
    }

    fun toggleAutoScroll() {
        _autoScrollEnabled.value = !_autoScrollEnabled.value
    }

    fun toggleFileLogging() {
        LogRepository.setFileLoggingEnabled(!LogRepository.fileLoggingEnabled.value)
    }

    fun clearLogs() {
        LogRepository.clear()
    }

    fun getClipboardText(): String {
        return LogRepository.formatForExport(filteredLogs.value)
    }

    fun getLogFilePath(): String? = LogRepository.getLogFilePath()
}
