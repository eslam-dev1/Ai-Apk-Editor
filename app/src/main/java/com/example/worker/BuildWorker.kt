package com.example.worker

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.model.LogLevel
import com.example.data.repository.LogRepository
import com.example.domain.model.BuildProgress
import com.example.domain.usecase.BuildApkUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class BuildWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val UNIQUE_WORK_NAME = "apk_build_work"
        const val KEY_OUTPUT_URI = "output_uri"
        const val KEY_DECODED_DIR_PATH = "decoded_dir_path"
        const val KEY_MIN_SDK = "min_sdk"

        const val KEY_PROGRESS = "progress"
        const val KEY_STAGE = "stage"
        const val KEY_DETAIL = "detail"

        const val KEY_SIGNED_APK_PATH = "signed_apk_path"
        const val KEY_SAVED_URI = "saved_uri"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_FILE_SIZE = "file_size"

        const val KEY_ERROR_STAGE = "error_stage"
        const val KEY_ERROR_MESSAGE = "error_message"
        const val KEY_ERROR_STACKTRACE = "error_stacktrace"
    }

    private val notificationHelper = NotificationHelper(context)
    private val buildApkUseCase = BuildApkUseCase(context)

    override suspend fun doWork(): Result {
        LogRepository.init(applicationContext)
        val outputUriStr = inputData.getString(KEY_OUTPUT_URI)
        if (outputUriStr.isNullOrBlank()) {
            val msg = "Missing destination URI for saving built APK."
            LogRepository.log(msg, LogLevel.ERROR)
            return Result.failure(workDataOf(KEY_ERROR_MESSAGE to msg))
        }

        val outputUri = Uri.parse(outputUriStr)
        val decodedDirPath = inputData.getString(KEY_DECODED_DIR_PATH)
        val minSdk = inputData.getInt(KEY_MIN_SDK, 26)

        try {
            setForeground(
                notificationHelper.createForegroundInfo(
                    progress = 0,
                    detail = "Initializing APK build pipeline…",
                    title = "Rebuilding APK...",
                    notificationId = NotificationHelper.BUILD_NOTIFICATION_ID
                )
            )
        } catch (_: Exception) {
            // Continue work even if foreground promotion is restricted
        }

        var finalResult: Result = Result.failure(
            workDataOf(KEY_ERROR_MESSAGE to "Build terminated unexpectedly.")
        )

        try {
            buildApkUseCase(
                outputUri = outputUri,
                decodedDirPath = decodedDirPath,
                minSdkVersion = minSdk
            ).collect { event ->
                when (event) {
                    is BuildProgress.Started -> {
                        LogRepository.log("Starting rebuild -> zipalign -> sign pipeline…", LogLevel.INFO)
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS to 2,
                                KEY_STAGE to "Starting",
                                KEY_DETAIL to "Preparing build workspace…"
                            )
                        )
                    }

                    is BuildProgress.Progress -> {
                        LogRepository.log(
                            "[${event.percent}%] ${event.stage}: ${event.detail}",
                            LogLevel.INFO
                        )
                        val notifTitle = when (event.stage) {
                            "Zipaligning" -> "Zipaligning APK..."
                            "Signing" -> "Signing APK..."
                            "Saving" -> "Saving APK..."
                            else -> "Rebuilding APK..."
                        }
                        notificationHelper.updateProgressNotification(
                            progress = event.percent,
                            detail = event.detail,
                            title = notifTitle,
                            notificationId = NotificationHelper.BUILD_NOTIFICATION_ID
                        )
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS to event.percent,
                                KEY_STAGE to event.stage,
                                KEY_DETAIL to event.detail
                            )
                        )
                    }

                    is BuildProgress.Completed -> {
                        LogRepository.log(
                            "Build complete! Signed APK saved (${event.fileName}, ${event.fileSizeBytes / 1024} KB)",
                            LogLevel.SUCCESS
                        )
                        notificationHelper.showResultNotification(
                            success = true,
                            message = "Saved ${event.fileName}",
                            successTitle = "APK Built & Signed",
                            failureTitle = "APK Build Failed",
                            notificationId = NotificationHelper.BUILD_RESULT_NOTIFICATION_ID
                        )
                        finalResult = Result.success(
                            workDataOf(
                                KEY_SIGNED_APK_PATH to event.signedApkPath,
                                KEY_SAVED_URI to event.savedUriString,
                                KEY_FILE_NAME to event.fileName,
                                KEY_FILE_SIZE to event.fileSizeBytes
                            )
                        )
                    }

                    is BuildProgress.Failed -> {
                        LogRepository.log(
                            message = "[${event.stage}] ${event.message}",
                            level = LogLevel.ERROR,
                            detail = event.stackTrace
                        )
                        notificationHelper.showResultNotification(
                            success = false,
                            message = event.message,
                            successTitle = "APK Built & Signed",
                            failureTitle = "APK Build Failed",
                            notificationId = NotificationHelper.BUILD_RESULT_NOTIFICATION_ID
                        )
                        finalResult = Result.failure(
                            workDataOf(
                                KEY_ERROR_STAGE to event.stage,
                                KEY_ERROR_MESSAGE to event.message,
                                KEY_ERROR_STACKTRACE to event.stackTrace
                            )
                        )
                    }
                }
            }
        } catch (ce: CancellationException) {
            withContext(NonCancellable) {
                LogRepository.log("APK build worker cancelled by user.", LogLevel.WARN)
                notificationHelper.cancelNotification(NotificationHelper.BUILD_NOTIFICATION_ID)
            }
            throw ce
        }

        return finalResult
    }
}
