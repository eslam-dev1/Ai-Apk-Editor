package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.LogLevel
import com.example.data.repository.LogRepository
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class LocalModelInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long
)

/**
 * Runs offline on-device LLM inference using MediaPipe GenAI Tasks (.task / .bin models).
 */
class LocalMediaPipeLlmEngine(
    private val context: Context
) : AiModelProvider {
    companion object {
        private const val MODELS_DIR = "apk_work/models"
        private const val DEFAULT_MAX_TOKENS = 1024
    }

    private val mutex = Mutex()
    private var llmInference: LlmInference? = null
    private var loadedModelPath: String? = null

    fun getCachedModelInfo(): LocalModelInfo? {
        val dir = File(context.filesDir, MODELS_DIR)
        val model = dir.listFiles()
            ?.firstOrNull { file ->
                file.isFile && (file.extension.equals("task", ignoreCase = true) ||
                    file.extension.equals("bin", ignoreCase = true))
            } ?: return null

        return LocalModelInfo(
            fileName = model.name,
            filePath = model.absolutePath,
            sizeBytes = model.length()
        )
    }

    suspend fun importModelFromUri(uri: Uri): Result<LocalModelInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveFileName(uri) ?: "local_model.task"
            val ext = fileName.substringAfterLast('.', "").lowercase()

            if (ext == "gguf") {
                throw IllegalArgumentException(
                    ".gguf models require llama.cpp native JNI libraries (.so). " +
                        "MediaPipe LLM Inference supports .task and .bin model bundles."
                )
            }
            if (ext != "task" && ext != "bin") {
                throw IllegalArgumentException(
                    "Unsupported model format '.$ext'. Please select a MediaPipe .task or .bin model file."
                )
            }

            val modelsDir = File(context.filesDir, MODELS_DIR).apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }
            val destFile = File(modelsDir, fileName)

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read selected model file.")

            inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            }

            check(destFile.exists() && destFile.length() > 0L) {
                "Imported model file is empty."
            }

            mutex.withLock {
                llmInference?.close()
                llmInference = null
                loadedModelPath = null
            }

            LogRepository.log(
                "Imported local MediaPipe model: $fileName (${destFile.length() / (1024 * 1024)} MB)",
                LogLevel.SUCCESS
            )

            LocalModelInfo(
                fileName = destFile.name,
                filePath = destFile.absolutePath,
                sizeBytes = destFile.length()
            )
        }
    }

    override suspend fun ask(context: String, question: String): String {
        val prompt = if (context.isBlank()) {
            question
        } else {
            "Context:\n$context\n\nQuestion: $question"
        }
        return generateResponse(prompt).getOrThrow()
    }

    suspend fun generateResponse(prompt: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val modelInfo = getCachedModelInfo()
                ?: throw IllegalStateException(
                    "No local .task or .bin model loaded. Tap 'Load Model (.task/.bin)' first."
                )

            val engine = mutex.withLock {
                val existing = llmInference
                if (existing != null && loadedModelPath == modelInfo.filePath) {
                    existing
                } else {
                    existing?.close()
                    LogRepository.log("Initializing MediaPipe LlmInference (${modelInfo.fileName})…", LogLevel.INFO)
                    val options = LlmInference.LlmInferenceOptions.builder()
                        .setModelPath(modelInfo.filePath)
                        .setMaxTokens(DEFAULT_MAX_TOKENS)
                        .build()
                    LlmInference.createFromOptions(context, options).also {
                        llmInference = it
                        loadedModelPath = modelInfo.filePath
                    }
                }
            }

            engine.generateResponse(prompt).ifBlank {
                "Local MediaPipe model returned an empty response."
            }
        }
    }

    fun close() {
        runCatching {
            llmInference?.close()
            llmInference = null
            loadedModelPath = null
        }
    }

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
