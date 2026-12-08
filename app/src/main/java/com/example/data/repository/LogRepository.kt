package com.example.data.repository

import android.content.Context
import com.example.data.model.LogItem
import com.example.data.model.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared singleton repository collecting structured operation logs from all workers,
 * use cases, and UI actions, with optional persistent file logging inside app storage.
 */
object LogRepository {

    private const val MAX_IN_MEMORY_LOGS = 2000
    private const val LOG_DIR_NAME = "apk_work/logs"
    private const val LOG_FILE_NAME = "operations.log"

    private val sequenceGenerator = AtomicLong(1L)
    private val fileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fileLock = Any()

    private var appContext: Context? = null
    private var logFile: File? = null

    private val _logs = MutableStateFlow<List<LogItem>>(emptyList())
    val logs: StateFlow<List<LogItem>> = _logs.asStateFlow()

    private val _fileLoggingEnabled = MutableStateFlow(true)
    val fileLoggingEnabled: StateFlow<Boolean> = _fileLoggingEnabled.asStateFlow()

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            val dir = File(context.applicationContext.filesDir, LOG_DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            logFile = File(dir, LOG_FILE_NAME)
        }
    }

    fun setFileLoggingEnabled(enabled: Boolean) {
        _fileLoggingEnabled.value = enabled
        log(
            message = if (enabled) {
                "File logging enabled (${logFile?.name ?: LOG_FILE_NAME})."
            } else {
                "File logging disabled (in-memory only)."
            },
            level = LogLevel.INFO
        )
    }

    fun log(message: String, level: LogLevel = LogLevel.INFO, detail: String? = null) {
        val timeStr = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
        val item = LogItem(
            id = sequenceGenerator.getAndIncrement(),
            timestamp = timeStr,
            message = message.trimEnd(),
            level = level,
            detail = detail?.takeIf { it.isNotBlank() }
        )
        _logs.update { current ->
            val next = current + item
            if (next.size > MAX_IN_MEMORY_LOGS) {
                next.takeLast(MAX_IN_MEMORY_LOGS)
            } else {
                next
            }
        }

        if (_fileLoggingEnabled.value) {
            appendToFileAsync(item)
        }
    }

    fun clear() {
        _logs.value = emptyList()
        val target = logFile ?: return
        fileScope.launch {
            synchronized(fileLock) {
                runCatching {
                    if (target.exists()) {
                        target.writeText("")
                    }
                }
            }
        }
    }

    fun getLogFilePath(): String? = logFile?.absolutePath

    fun formatForExport(items: List<LogItem> = _logs.value): String {
        if (items.isEmpty()) return ""
        return buildString {
            items.forEach { item ->
                append('[')
                append(item.timestamp)
                append("] [")
                append(item.level.name)
                append("] ")
                appendLine(item.message)
                if (!item.detail.isNullOrBlank()) {
                    appendLine(item.detail.trimEnd())
                }
            }
        }
    }

    private fun appendToFileAsync(item: LogItem) {
        val target = logFile ?: return
        fileScope.launch {
            synchronized(fileLock) {
                runCatching {
                    target.parentFile?.mkdirs()
                    val line = buildString {
                        append('[')
                        append(item.timestamp)
                        append("] [")
                        append(item.level.name)
                        append("] ")
                        appendLine(item.message)
                        if (!item.detail.isNullOrBlank()) {
                            appendLine(item.detail.trimEnd())
                        }
                    }
                    target.appendText(line)
                }
            }
        }
    }
}
