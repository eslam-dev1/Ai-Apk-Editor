package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.ai.CodingModelCatalog
import com.example.data.ai.GeminiProvider
import com.example.data.ai.LocalMediaPipeLlmEngine
import com.example.data.ai.LocalModelInfo
import com.example.data.remote.GroqProvider
import com.example.data.remote.OpenRouterProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AiProvider(
    val providerKey: String,
    val displayName: String,
    val defaultModel: String,
    val badgeLabel: String,
    val description: String
) {
    GEMINI(
        providerKey = "gemini",
        displayName = "Gemini (Firebase AI)",
        defaultModel = GeminiProvider.DEFAULT_MODEL,
        badgeLabel = "Cloud • App Check",
        description = "Keyless cloud reasoning via Firebase AI Logic"
    ),
    OPENROUTER(
        providerKey = "openrouter",
        displayName = "OpenRouter",
        defaultModel = OpenRouterProvider.DEFAULT_MODEL,
        badgeLabel = "Cloud • Top Coding",
        description = "Powerful coding models (Claude, Qwen3 Coder, DeepSeek)"
    ),
    GROQ(
        providerKey = "groq",
        displayName = "Groq",
        defaultModel = GroqProvider.DEFAULT_MODEL,
        badgeLabel = "Cloud • Ultra-Fast",
        description = "Ultra-fast LPU inference (Llama 3.3, Qwen3, DeepSeek R1)"
    ),
    LOCAL_MEDIAPIPE(
        providerKey = "local",
        displayName = "Local AI (.task/.bin)",
        defaultModel = "MediaPipe LlmInference",
        badgeLabel = "Offline • Privacy",
        description = "100% offline on-device MediaPipe inference"
    )
}

class AiAssistantRepository(
    context: Context
) {
    private val geminiProvider = GeminiProvider()
    private val localEngine = LocalMediaPipeLlmEngine(context)

    private val assistantService: AiAssistantService
        get() = AiAssistantService(
            gemini = geminiProvider,
            openRouter = BuildConfig.OPENROUTER_API_KEY
                .takeIf { hasValidSecret(it, "MY_OPENROUTER_API_KEY") }
                ?.let { OpenRouterProvider(it) },
            groq = BuildConfig.GROQ_API_KEY
                .takeIf { hasValidSecret(it, "MY_GROQ_API_KEY") }
                ?.let { GroqProvider(it) },
            local = localEngine
        )

    fun getLocalModelInfo(): LocalModelInfo? = localEngine.getCachedModelInfo()

    suspend fun importLocalModel(uri: Uri): Result<LocalModelInfo> {
        return localEngine.importModelFromUri(uri)
    }

    fun isProviderConfigured(provider: AiProvider): Boolean {
        return when (provider) {
            AiProvider.GEMINI -> true
            AiProvider.OPENROUTER -> hasValidSecret(BuildConfig.OPENROUTER_API_KEY, "MY_OPENROUTER_API_KEY")
            AiProvider.GROQ -> hasValidSecret(BuildConfig.GROQ_API_KEY, "MY_GROQ_API_KEY")
            AiProvider.LOCAL_MEDIAPIPE -> localEngine.getCachedModelInfo() != null
        }
    }

    suspend fun ask(
        provider: AiProvider,
        userPrompt: String,
        apkContext: String = "",
        modelId: String = CodingModelCatalog.AUTO_MODEL_ID
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            assistantService.ask(
                providerType = provider.providerKey,
                context = apkContext,
                question = userPrompt,
                modelId = modelId
            )
        }
    }

    fun close() {
        localEngine.close()
    }

    private fun hasValidSecret(value: String?, placeholder: String): Boolean {
        return !value.isNullOrBlank() &&
            value != placeholder &&
            !value.endsWith("...")
    }
}
