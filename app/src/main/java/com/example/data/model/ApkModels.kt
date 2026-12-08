package com.example.data.model

import android.graphics.Bitmap

data class ApkInfo(
    val fileName: String,
    val filePath: String,
    val fileSize: Long,
    val packageName: String = "com.example.app",
    val versionName: String = "1.0",
    val versionCode: Long = 1L,
    val appName: String = "Unknown App",
    val iconBitmap: Bitmap? = null,
    val minSdkVersion: Int? = null,
    val targetSdkVersion: Int? = null,
    val fileEntries: List<ApkFileEntry> = emptyList()
)

data class ApkFileEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val children: List<ApkFileEntry> = emptyList()
)

data class LogItem(
    val id: Long = System.currentTimeMillis(),
    val timestamp: String,
    val message: String,
    val level: LogLevel = LogLevel.INFO,
    val detail: String? = null
)

enum class LogLevel {
    INFO, SUCCESS, WARN, ERROR
}

data class QuickEditConfig(
    val newAppName: String = "",
    val newVersionName: String = "",
    val newVersionCode: String = "",
    val newIconUri: String? = null
)
