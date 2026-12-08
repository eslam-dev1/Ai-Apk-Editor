package com.example.data.repository

import android.content.Context
import com.example.data.model.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class CrashReport(
    val title: String,
    val message: String,
    val stackTrace: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Top-level error & uncaught exception boundary repository.
 * Persists fatal uncaught exceptions so the user sees a friendly error screen
 * with an expandable stack trace on launch or immediately if caught in-process.
 */
object CrashHandlerRepository {

    private const val LAST_CRASH_FILE = "last_crash_report.txt"
    private const val DELIMITER = "\n---STACKTRACE---\n"

    private val _activeCrash = MutableStateFlow<CrashReport?>(null)
    val activeCrash: StateFlow<CrashReport?> = _activeCrash.asStateFlow()

    private var crashFile: File? = null

    fun install(context: Context) {
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, "apk_work/logs").apply { mkdirs() }
        val file = File(dir, LAST_CRASH_FILE)
        crashFile = file

        loadPendingCrashIfAny(file)

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = throwable.stackTraceToString()
                val msg = throwable.localizedMessage ?: throwable::class.java.simpleName
                val title = "Uncaught Error on ${thread.name}"
                LogRepository.log(
                    message = "$title: $msg",
                    level = LogLevel.ERROR,
                    detail = trace
                )
                file.writeText("$title\n$msg$DELIMITER$trace")
                _activeCrash.value = CrashReport(
                    title = title,
                    message = msg,
                    stackTrace = trace
                )
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun reportNonFatalBoundaryError(title: String, throwable: Throwable) {
        val trace = throwable.stackTraceToString()
        val msg = throwable.localizedMessage ?: throwable::class.java.simpleName
        LogRepository.log(message = "$title: $msg", level = LogLevel.ERROR, detail = trace)
        _activeCrash.value = CrashReport(
            title = title,
            message = msg,
            stackTrace = trace
        )
    }

    fun clearActiveCrash() {
        _activeCrash.value = null
        runCatching {
            if (crashFile?.exists() == true) {
                crashFile?.delete()
            }
        }
    }

    private fun loadPendingCrashIfAny(file: File) {
        if (!file.exists()) return
        runCatching {
            val content = file.readText()
            if (content.isNotBlank()) {
                val parts = content.split(DELIMITER, limit = 2)
                val headerLines = parts[0].lines()
                val title = headerLines.getOrNull(0)?.ifBlank { null } ?: "Previous Session Error"
                val message = headerLines.getOrNull(1)?.ifBlank { null } ?: "Unexpected error"
                val trace = parts.getOrNull(1).orEmpty()
                _activeCrash.value = CrashReport(
                    title = title,
                    message = message,
                    stackTrace = trace
                )
                LogRepository.log("Recovered crash report from previous session.", LogLevel.WARN, trace)
            }
            file.delete()
        }
    }
}
