package com.example.domain.model

sealed interface BuildProgress {
    data object Started : BuildProgress
    data class Progress(
        val percent: Int,
        val stage: String,
        val detail: String
    ) : BuildProgress

    data class Completed(
        val signedApkPath: String,
        val savedUriString: String,
        val fileName: String,
        val fileSizeBytes: Long
    ) : BuildProgress

    data class Failed(
        val stage: String,
        val message: String,
        val stackTrace: String
    ) : BuildProgress
}
