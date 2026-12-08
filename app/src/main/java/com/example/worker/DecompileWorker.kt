package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.model.LogLevel
import com.example.data.repository.LogRepository
import com.example.domain.model.DecompileProgress
import com.example.domain.usecase.DecompileUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class DecompileWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val UNIQUE_WORK_NAME = "apk_decompile_work"
        const val KEY_INPUT_APK_PATH = "input_apk_path"
        const val KEY_OUTPUT_DIR_PATH = "output_dir_path"

        const val KEY_PROGRESS = "progress"
        const val KEY_STAGE = "stage"
        const val KEY_DETAIL = "detail"

        const val KEY_OUTPUT_DIR = "output_dir"
        const val KEY_TOTAL_FILES = "total_files"
        const val KEY_ERROR_MESSAGE = "error_message"
        const val KEY_ERROR_STACKTRACE = "error_stacktrace"
    }

    private val notificationHelper = NotificationHelper(context)
    private val decompileUseCase = DecompileUseCase(context)

    override suspend fun doWork(): Result {
        LogRepository.init(applicationContext)
        val inputApkPath = inputData.getString(KEY_INPUT_APK_PATH)
        if (inputApkPath.isNullOrBlank()) {
            val msg = "Missing input APK path for decompilation."
            LogRepository.log(msg, LogLevel.ERROR)
            return Result.failure(workDataOf(KEY_ERROR_MESSAGE to msg))
        }

        val outputDirPath = inputData.getString(KEY_OUTPUT_DIR_PATH)

        try {
            setForeground(notificationHelper.createForegroundInfo(0, "Starting APKEditor-ng…"))
        } catch (_: Exception) {
            // Continue work even if foreground promotion is restricted
        }

        var finalResult: Result = Result.failure(
            workDataOf(KEY_ERROR_MESSAGE to "Decompilation ended unexpectedly.")
        )

        try {
            decompileUseCase(inputApkPath, outputDirPath).collect { event ->
                when (event) {
                    is DecompileProgress.Started -> {
                        LogRepository.log(
                            "Starting APKEditor-ng decompilation: ${event.apkPath}",
                            LogLevel.INFO
                        )
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS to 2,
                                KEY_STAGE to "Starting",
                                KEY_DETAIL to "Preparing APKEditor-ng…"
                            )
                        )
                    }

                    is DecompileProgress.Progress -> {
                        LogRepository.log(
                            "[${event.percent}%] ${event.stage}: ${event.detail}",
                            LogLevel.INFO
                        )
                        notificationHelper.updateProgressNotification(
                            progress = event.percent,
                            detail = "${event.stage} (${event.percent}%)"
                        )
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS to event.percent,
                                KEY_STAGE to event.stage,
                                KEY_DETAIL to event.detail
                            )
                        )
                    }

                    is DecompileProgress.Completed -> {
                        LogRepository.log(
                            "Decompilation finished: ${event.totalFiles} entries in ${event.outputDir}",
                            LogLevel.SUCCESS
                        )
                        notificationHelper.showResultNotification(
                            success = true,
                            message = "Decoded ${event.totalFiles} entries"
                        )
                        finalResult = Result.success(
                            workDataOf(
                                KEY_OUTPUT_DIR to event.outputDir,
                                KEY_TOTAL_FILES to event.totalFiles
                            )
                        )
                    }

                    is DecompileProgress.Failed -> {
                        LogRepository.log(
                            message = "Decompilation failed: ${event.message}",
                            level = LogLevel.ERROR,
                            detail = event.stackTrace
                        )
                        notificationHelper.showResultNotification(
                            success = false,
                            message = event.message
                        )
                        finalResult = Result.failure(
                            workDataOf(
                                KEY_ERROR_MESSAGE to event.message,
                                KEY_ERROR_STACKTRACE to event.stackTrace
                            )
                        )
                    }
                }
            }
        } catch (ce: CancellationException) {
            withContext(NonCancellable) {
                LogRepository.log("Decompilation worker cancelled by user.", LogLevel.WARN)
                notificationHelper.cancelNotification(NotificationHelper.DECOMPILE_NOTIFICATION_ID)
            }
            throw ce
        }

        return finalResult
    }
}
