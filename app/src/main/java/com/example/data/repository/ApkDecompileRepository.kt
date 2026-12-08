package com.example.data.repository

import android.content.Context
import com.example.domain.model.DecodedFileNode
import com.reandroid.apk.APKLogger
import com.reandroid.apk.ApkModule
import com.reandroid.apk.ApkModuleXmlDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

class ApkDecompileRepository(
    private val context: Context
) {
    companion object {
        const val WORK_DIR_NAME = "apk_work"
        const val DECODED_DIR_NAME = "decoded"
    }

    fun getDefaultDecodedDir(): File {
        return File(File(context.filesDir, WORK_DIR_NAME), DECODED_DIR_NAME)
    }

    suspend fun decodeApk(
        inputApkPath: String,
        outputDir: File,
        onProgress: suspend (percent: Int, stage: String, detail: String) -> Unit
    ): List<DecodedFileNode> = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()

        val inputFile = File(inputApkPath)
        require(inputFile.exists() && inputFile.isFile) {
            "Input APK file does not exist: $inputApkPath"
        }

        onProgress(5, "Preparing workspace", "Cleaning previous decoded output…")
        currentCoroutineContext().ensureActive()
        DecodedWorkspaceBackupManager(context).clearBackup()
        if (outputDir.exists()) {
            outputDir.deleteRecursively()
        }
        if (!outputDir.mkdirs() && !outputDir.exists()) {
            throw IllegalStateException("Failed to create decoded directory: ${outputDir.absolutePath}")
        }

        currentCoroutineContext().ensureActive()
        onProgress(15, "Loading APK module", "Parsing archive, AndroidManifest.xml, and resources.arsc…")
        val apkModule = ApkModule.loadApkFile(inputFile)

        val jobContext = currentCoroutineContext()
        val logger = object : APKLogger {
            override fun logMessage(msg: String?) {
                jobContext.ensureActive()
                if (!msg.isNullOrBlank()) {
                    LogRepository.log("[APKEditor] $msg")
                }
            }

            override fun logError(msg: String?, tr: Throwable?) {
                val trace = tr?.stackTraceToString()
                LogRepository.log(
                    message = "[APKEditor Error] ${msg ?: tr?.message ?: "Unknown error"}",
                    level = com.example.data.model.LogLevel.ERROR,
                    detail = trace
                )
            }

            override fun logVerbose(msg: String?) {
                jobContext.ensureActive()
                if (!msg.isNullOrBlank()) {
                    LogRepository.log("[APKEditor] $msg")
                }
            }
        }

        apkModule.setAPKLogger(logger)

        currentCoroutineContext().ensureActive()
        onProgress(35, "Decoding resources & XML", "Running APKEditor XML decoder into ${outputDir.name}/…")
        val decoder = ApkModuleXmlDecoder(apkModule)
        decoder.decode(outputDir)

        currentCoroutineContext().ensureActive()
        onProgress(85, "Indexing decoded files", "Building expandable workspace file tree…")
        val nodes = scanDirectoryTree(outputDir) {
            jobContext.ensureActive()
        }
        onProgress(100, "Decompilation complete", "Decoded ${nodes.size} entries")
        nodes
    }

    suspend fun scanDecodedDirectory(outputDir: File = getDefaultDecodedDir()): List<DecodedFileNode> =
        withContext(Dispatchers.IO) {
            if (!outputDir.exists() || !outputDir.isDirectory) {
                emptyList()
            } else {
                val jobContext = currentCoroutineContext()
                scanDirectoryTree(outputDir) { jobContext.ensureActive() }
            }
        }

    private fun scanDirectoryTree(
        rootDir: File,
        checkActive: (() -> Unit)? = null
    ): List<DecodedFileNode> {
        val result = mutableListOf<DecodedFileNode>()

        fun traverse(dir: File, parentRelPath: String, depth: Int) {
            checkActive?.invoke()
            val children = dir.listFiles()
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?: return

            for (child in children) {
                checkActive?.invoke()
                val relPath = if (parentRelPath.isEmpty()) child.name else "$parentRelPath/${child.name}"
                val count = if (child.isDirectory) child.listFiles()?.size ?: 0 else 0
                result.add(
                    DecodedFileNode(
                        path = child.absolutePath,
                        relativePath = relPath,
                        parentRelativePath = parentRelPath,
                        name = child.name,
                        isDirectory = child.isDirectory,
                        size = if (child.isDirectory) 0L else child.length(),
                        depth = depth,
                        childCount = count
                    )
                )
                if (child.isDirectory) {
                    traverse(child, relPath, depth + 1)
                }
            }
        }

        traverse(rootDir, "", 0)
        return result
    }
}
