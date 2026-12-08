package com.example.data.remote

import com.example.data.ai.AiModelProvider
import com.example.data.ai.CodingModelCatalog
import com.example.data.model.LogLevel
import com.example.data.remote.model.ChatCompletionRequest
import com.example.data.remote.model.ChatMessageDto
import com.example.data.repository.AiProvider
import com.example.data.repository.LogRepository
import kotlinx.coroutines.CancellationException

/**
 * OpenRouter client using Retrofit/OkHttp against OpenRouter's OpenAI-compatible
 * `/api/v1/chat/completions` endpoint with automatic coding-model fallback when `auto` is selected.
 */
class OpenRouterProvider(
    private val apiKey: String
) : AiModelProvider {
    companion object {
        const val DEFAULT_MODEL = "anthropic/claude-sonnet-4.5"
        private const val SYSTEM_PROMPT =
            "You are an expert Android reverse-engineering and APK modification assistant. " +
                "Provide concise, accurate guidance on AndroidManifest.xml, resources.arsc, smali patching, and APK signing."
    }

    override suspend fun ask(context: String, question: String): String {
        return ask(context = context, question = question, model = CodingModelCatalog.AUTO_MODEL_ID)
    }

    suspend fun ask(
        context: String,
        question: String,
        model: String
    ): String {
        val candidates = if (model == CodingModelCatalog.AUTO_MODEL_ID || model.isBlank()) {
            CodingModelCatalog.autoFallbackIds(AiProvider.OPENROUTER)
        } else {
            listOf(model)
        }

        val userContent = if (context.isBlank()) {
            question
        } else {
            "Context:\n$context\n\nQuestion: $question"
        }

        var lastError: Throwable? = null
        for ((index, candidateModel) in candidates.withIndex()) {
            try {
                LogRepository.log("OpenRouter requesting model: $candidateModel", LogLevel.INFO)
                val request = ChatCompletionRequest(
                    model = candidateModel,
                    messages = listOf(
                        ChatMessageDto(role = "system", content = SYSTEM_PROMPT),
                        ChatMessageDto(role = "user", content = userContent)
                    )
                )

                val response = AiCloudClientFactory.openRouterService.createChatCompletion(
                    authorization = "Bearer $apiKey",
                    httpReferer = "https://github.com/ai-apk-editor",
                    appTitle = "AI APK Editor",
                    request = request
                )

                if (response.error != null) {
                    throw IllegalStateException(response.error.message ?: "OpenRouter API error")
                }

                val content = response.choices.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Empty response from $candidateModel")

                return if (candidates.size > 1) {
                    "[Model: $candidateModel]\n\n$content"
                } else {
                    content
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                if (index < candidates.lastIndex) {
                    LogRepository.log(
                        "OpenRouter fallback from $candidateModel (${t.localizedMessage ?: "error"})…",
                        LogLevel.WARN
                    )
                }
            }
        }

        throw lastError ?: IllegalStateException("No OpenRouter coding model could fulfill the request.")
    }
}
