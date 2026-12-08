package com.example.data.repository

import com.example.data.ai.CodingModelCatalog
import com.example.data.ai.GeminiProvider
import com.example.data.ai.LocalMediaPipeLlmEngine
import com.example.data.remote.GroqProvider
import com.example.data.remote.OpenRouterProvider

/**
 * Unified router dispatching APK analysis prompts across Gemini, OpenRouter,
 * Groq, and on-device MediaPipe LLM providers with optional model selection.
 */
class AiAssistantService(
    private val gemini: GeminiProvider,
    private val openRouter: OpenRouterProvider?,
    private val groq: GroqProvider?,
    private val local: LocalMediaPipeLlmEngine?
) {
    suspend fun ask(
        providerType: String,
        context: String,
        question: String,
        modelId: String = CodingModelCatalog.AUTO_MODEL_ID
    ): String {
        return when (providerType.lowercase()) {
            "gemini" -> gemini.ask(context = context, question = question)
            "openrouter" -> (openRouter
                ?: throw IllegalStateException(
                    "OPENROUTER_API_KEY is not configured. Set it in the AI Studio Secrets panel (or local .env)."
                )).ask(context = context, question = question, model = modelId)
            "groq" -> (groq
                ?: throw IllegalStateException(
                    "GROQ_API_KEY is not configured. Set it in the AI Studio Secrets panel (or local .env)."
                )).ask(context = context, question = question, model = modelId)
            "local" -> (local
                ?: throw IllegalStateException("Local AI is not available."))
                .ask(context = context, question = question)
            else -> throw IllegalArgumentException("Unknown AI provider: $providerType")
        }
    }
}
