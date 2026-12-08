package com.example.data.repository

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import com.example.data.model.ApkFileEntry
import com.example.data.model.ApkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipException
import java.util.zip.ZipFile

class ApkInfoRepository(
    private val context: Context
) {
    companion object {
        private const val TAG = "ApkInfoRepository"
        private const val WORK_DIR_NAME = "apk_work"
        private const val INPUT_APK_NAME = "input.apk"
    }

    suspend fun importAndParseApk(uri: Uri): Result<ApkInfo> = withContext(Dispatchers.IO) {
        try {
            val displayName = resolveDisplayName(uri)
            if (!isApkFileName(displayName)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Invalid file type. Please select a valid .apk file.")
                )
            }

            val workDir = File(context.filesDir, WORK_DIR_NAME)
            if (!workDir.exists() && !workDir.mkdirs()) {
                return@withContext Result.failure(
                    IllegalStateException("Unable to create internal working directory.")
                )
            }

            val destFile = File(workDir, INPUT_APK_NAME)
            if (destFile.exists()) {
                destFile.delete()
            }

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(
                    IllegalStateException("Could not open the selected APK file.")
                )

            inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                return@withContext Result.failure(
                    IllegalArgumentException("The selected APK file is empty.")
                )
            }

            parseApkFile(destFile, displayName ?: INPUT_APK_NAME)
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission error reading APK URI", e)
            Result.failure(IllegalStateException("Access denied to the selected file."))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import APK", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Unexpected error while importing APK.")
            )
        }
    }

    suspend fun parseApkFromPath(filePath: String): Result<ApkInfo> = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists() || !file.isFile || file.length() == 0L) {
            return@withContext Result.failure(
                IllegalStateException("Cached APK file not found at $filePath")
            )
        }
        parseApkFile(file, file.name)
    }

    private fun parseApkFile(apkFile: File, displayName: String): Result<ApkInfo> {
        val entries = mutableListOf<ApkFileEntry>()
        var hasManifest = false

        try {
            ZipFile(apkFile).use { zip ->
                val zipEntries = zip.entries()
                while (zipEntries.hasMoreElements()) {
                    val entry = zipEntries.nextElement()
                    if (entry.name == "AndroidManifest.xml") {
                        hasManifest = true
                    }
                    val cleanName = entry.name.trimEnd('/').substringAfterLast('/')
                    entries.add(
                        ApkFileEntry(
                            path = entry.name,
                            name = cleanName.ifEmpty { entry.name },
                            isDirectory = entry.isDirectory || entry.name.endsWith('/'),
                            size = entry.size.coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (e: ZipException) {
            Log.e(TAG, "Corrupt ZIP/APK archive", e)
            apkFile.delete()
            return Result.failure(
                IllegalArgumentException("Corrupt APK: The file is not a valid Android package archive.")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error inspecting APK archive", e)
            apkFile.delete()
            return Result.failure(
                IllegalArgumentException("Unable to inspect APK structure: ${e.localizedMessage}")
            )
        }

        if (!hasManifest) {
            apkFile.delete()
            return Result.failure(
                IllegalArgumentException("Invalid APK: Missing AndroidManifest.xml.")
            )
        }

        val pm = context.packageManager
        val packageInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
            ?: run {
                apkFile.delete()
                return Result.failure(
                    IllegalArgumentException("Corrupt APK: Unable to parse package manifest metadata.")
                )
            }

        val appInfo = packageInfo.applicationInfo
        if (appInfo != null) {
            appInfo.sourceDir = apkFile.absolutePath
            appInfo.publicSourceDir = apkFile.absolutePath
        }

        val appLabel = try {
            appInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
                ?: packageInfo.packageName
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load app label", e)
            packageInfo.packageName
        }

        val iconBitmap: Bitmap? = try {
            appInfo?.loadIcon(pm)?.toBitmap(width = 192, height = 192)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load app icon", e)
            null
        }

        val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        val versionName = packageInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0"

        return Result.success(
            ApkInfo(
                fileName = displayName,
                filePath = apkFile.absolutePath,
                fileSize = apkFile.length(),
                packageName = packageInfo.packageName,
                versionName = versionName,
                versionCode = versionCode,
                appName = appLabel,
                iconBitmap = iconBitmap,
                minSdkVersion = appInfo?.minSdkVersion,
                targetSdkVersion = appInfo?.targetSdkVersion,
                fileEntries = entries.sortedBy { it.path }
            )
        )
    }

    private fun getArchivePackageInfo(pm: PackageManager, archiveFilePath: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    archiveFilePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(archiveFilePath, PackageManager.GET_META_DATA)
            }
        } catch (e: Exception) {
            Log.e(TAG, "getPackageArchiveInfo failed", e)
            null
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            return cursor.getString(idx)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to query display name", e)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun isApkFileName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return name.trim().endsWith(".apk", ignoreCase = true)
    }
}
