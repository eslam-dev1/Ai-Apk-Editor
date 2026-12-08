package com.example.data.repository

import com.example.data.model.LogItem
import com.example.data.model.LogLevel
import kotlinx.coroutines.flow.StateFlow

/**
 * Facade delegating to [LogRepository] so all workers, use cases, and repositories
 * stream into the unified shared log pipeline.
 */
object OperationLogStore {
    val logs: StateFlow<List<LogItem>>
        get() = LogRepository.logs

    fun log(message: String, level: LogLevel = LogLevel.INFO, detail: String? = null) {
        LogRepository.log(message = message, level = level, detail = detail)
    }

    fun clear() {
        LogRepository.clear()
    }
}
