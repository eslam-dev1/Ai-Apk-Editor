package com.example.domain.usecase

import android.content.Context
import com.example.data.repository.ApkDecompileRepository
import com.example.domain.model.DecompileProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import java.io.File

class DecompileUseCase(
    private val context: Context
) {
    private val repository = ApkDecompileRepository(context)

    operator fun invoke(
        inputApkPath: String,
        outputDirPath: String? = null
    ): Flow<DecompileProgress> = channelFlow {
        currentCoroutineContext().ensureActive()
        send(DecompileProgress.Started(inputApkPath))
        val targetDir = if (outputDirPath.isNullOrBlank()) {
            repository.getDefaultDecodedDir()
        } else {
            File(outputDirPath)
        }

        try {
            val fileTree = repository.decodeApk(
                inputApkPath = inputApkPath,
                outputDir = targetDir
            ) { percent, stage, detail ->
                currentCoroutineContext().ensureActive()
                send(DecompileProgress.Progress(percent, stage, detail))
            }
            send(
                DecompileProgress.Completed(
                    outputDir = targetDir.absolutePath,
                    totalFiles = fileTree.size,
                    fileTree = fileTree
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            send(
                DecompileProgress.Failed(
                    message = t.localizedMessage ?: "APK decompilation failed.",
                    stackTrace = t.stackTraceToString()
                )
            )
        }
    }.flowOn(Dispatchers.IO)
}
