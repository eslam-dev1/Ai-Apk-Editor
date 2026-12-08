package com.example.domain.usecase

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.LogLevel
import com.example.data.repository.ApkDecompileRepository
import com.example.data.repository.LogRepository
import com.example.data.security.ApkSigningHelper
import com.example.data.security.KeystoreManager
import com.example.data.util.ZipAlignHelper
import com.example.domain.model.BuildProgress
import com.reandroid.apk.APKLogger
import com.reandroid.apk.ApkModuleXmlEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileInputStream

class BuildApkUseCase(
    private val context: Context
) {
    private val decompileRepository = ApkDecompileRepository(context)
    private val keystoreManager = KeystoreManager(context)

    operator fun invoke(
        outputUri: Uri,
        decodedDirPath: String? = null,
        minSdkVersion: Int = 26
    ): Flow<BuildProgress> = channelFlow {
        val jobContext = currentCoroutineContext()
        jobContext.ensureActive()
        send(BuildProgress.Started)

        val decodedDir = if (decodedDirPath.isNullOrBlank()) {
            decompileRepository.getDefaultDecodedDir()
        } else {
            File(decodedDirPath)
        }

        if (!decodedDir.exists() || !decodedDir.isDirectory || decodedDir.listFiles().isNullOrEmpty()) {
            val msg = "Decoded workspace not found. Please decompile the APK first."
            send(BuildProgress.Failed("Pre-check", msg, ""))
            return@channelFlow
        }

        val buildDir = File(File(context.filesDir, ApkDecompileRepository.WORK_DIR_NAME), "build").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val unsignedApk = File(buildDir, "unsigned.apk")
        val alignedApk = File(buildDir, "aligned.apk")
        val signedApk = File(buildDir, "signed_output.apk")

        // Stage 1: Rebuild decoded folder -> unsigned APK via APKEditor-ng (ARSCLib)
        jobContext.ensureActive()
        send(
            BuildProgress.Progress(
                percent = 10,
                stage = "Rebuilding",
                detail = "Compiling XML resources & packaging unsigned APK with APKEditor-ng…"
            )
        )
        try {
            val logger = object : APKLogger {
                override fun logMessage(msg: String?) {
                    jobContext.ensureActive()
                    if (!msg.isNullOrBlank()) {
                        LogRepository.log("[APKEditor Build] $msg")
                    }
                }

                override fun logError(msg: String?, tr: Throwable?) {
                    LogRepository.log(
                        message = "[APKEditor Build Error] ${msg ?: tr?.message ?: "Unknown error"}",
                        level = LogLevel.ERROR,
                        detail = tr?.stackTraceToString()
                    )
                }

                override fun logVerbose(msg: String?) {
                    jobContext.ensureActive()
                    if (!msg.isNullOrBlank()) {
                        LogRepository.log("[APKEditor Build] $msg")
                    }
                }
            }

            val encoder = ApkModuleXmlEncoder()
            val apkModule = encoder.apkModule
            apkModule.setAPKLogger(logger)
            encoder.scanDirectory(decodedDir)

            jobContext.ensureActive()
            send(
                BuildProgress.Progress(
                    percent = 38,
                    stage = "Rebuilding",
                    detail = "Writing unsigned APK container…"
                )
            )
            apkModule.writeApk(unsignedApk)
            check(unsignedApk.exists() && unsignedApk.length() > 0L) {
                "APKEditor produced an empty unsigned APK."
            }
        } catch (ce: CancellationException) {
            buildDir.deleteRecursively()
            throw ce
        } catch (t: Throwable) {
            send(
                BuildProgress.Failed(
                    stage = "Rebuild",
                    message = "Rebuild failed: ${t.localizedMessage ?: "Unknown APKEditor error"}",
                    stackTrace = t.stackTraceToString()
                )
            )
            return@channelFlow
        }

        // Stage 2: Zipalign
        jobContext.ensureActive()
        send(
            BuildProgress.Progress(
                percent = 50,
                stage = "Zipaligning",
                detail = "Aligning uncompressed entries & native libraries (4B / 4KB)…"
            )
        )
        try {
            ZipAlignHelper.align(
                inputApk = unsignedApk,
                outputApk = alignedApk,
                checkActive = { jobContext.ensureActive() }
            ) { processed, total ->
                val pct = 50 + ((processed.toFloat() / total) * 20f).toInt()
                trySend(
                    BuildProgress.Progress(
                        percent = pct.coerceIn(50, 70),
                        stage = "Zipaligning",
                        detail = "Aligned $processed / $total entries"
                    )
                )
            }
            check(alignedApk.exists() && alignedApk.length() > 0L) {
                "Zipalign produced an empty APK."
            }
        } catch (ce: CancellationException) {
            buildDir.deleteRecursively()
            throw ce
        } catch (t: Throwable) {
            send(
                BuildProgress.Failed(
                    stage = "Zipalign",
                    message = "Zipalign failed: ${t.localizedMessage ?: "Alignment error"}",
                    stackTrace = t.stackTraceToString()
                )
            )
            return@channelFlow
        }

        // Stage 3: Sign with apksig + auto-generated keystore
        jobContext.ensureActive()
        send(
            BuildProgress.Progress(
                percent = 74,
                stage = "Signing",
                detail = "Loading or generating keystore.jks (EncryptedSharedPreferences)…"
            )
        )
        try {
            val credentials = keystoreManager.getOrCreateSigningCredentials()
            jobContext.ensureActive()
            send(
                BuildProgress.Progress(
                    percent = 82,
                    stage = "Signing",
                    detail = "Signing APK (v1 + v2 + v3) via apksig…"
                )
            )
            ApkSigningHelper.signApk(
                inputApk = alignedApk,
                outputApk = signedApk,
                credentials = credentials,
                minSdkVersion = minSdkVersion
            )
            check(signedApk.exists() && signedApk.length() > 0L) {
                "apksig produced an empty signed APK."
            }
        } catch (ce: CancellationException) {
            buildDir.deleteRecursively()
            throw ce
        } catch (t: Throwable) {
            send(
                BuildProgress.Failed(
                    stage = "Signing",
                    message = "Signing failed: ${t.localizedMessage ?: "apksig error"}",
                    stackTrace = t.stackTraceToString()
                )
            )
            return@channelFlow
        }

        // Stage 4: Save to user-selected SAF URI
        jobContext.ensureActive()
        send(
            BuildProgress.Progress(
                percent = 94,
                stage = "Saving",
                detail = "Writing signed APK to selected destination via SAF…"
            )
        )
        try {
            val outStream = context.contentResolver.openOutputStream(outputUri)
                ?: throw IllegalStateException("Unable to open output stream for selected destination.")
            outStream.use { output ->
                FileInputStream(signedApk).use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        jobContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
        } catch (ce: CancellationException) {
            buildDir.deleteRecursively()
            throw ce
        } catch (t: Throwable) {
            send(
                BuildProgress.Failed(
                    stage = "Save APK",
                    message = "Failed to save signed APK: ${t.localizedMessage ?: "SAF write error"}",
                    stackTrace = t.stackTraceToString()
                )
            )
            return@channelFlow
        }

        val resolvedName = resolveFileName(outputUri) ?: signedApk.name
        send(
            BuildProgress.Completed(
                signedApkPath = signedApk.absolutePath,
                savedUriString = outputUri.toString(),
                fileName = resolvedName,
                fileSizeBytes = signedApk.length()
            )
        )
    }.flowOn(Dispatchers.IO)

    private fun resolveFileName(uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
