package com.example.data.ai

import com.example.data.repository.AiProvider

data class CodingModelOption(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String,
    val isAuto: Boolean = false
)

object CodingModelCatalog {

    const val AUTO_MODEL_ID = "auto"

    val openRouterModels: List<CodingModelOption> = listOf(
        CodingModelOption(
            id = AUTO_MODEL_ID,
            displayName = "Auto (Best Coding Model)",
            badge = "Smart Router",
            description = "Automatically picks the top coding model with fallback",
            isAuto = true
        ),
        CodingModelOption(
            id = "anthropic/claude-sonnet-4.5",
            displayName = "Claude Sonnet 4.5",
            badge = "Top Refactoring",
            description = "Best for complex Smali logic, Java/Kotlin & multi-file edits"
        ),
        CodingModelOption(
            id = "qwen/qwen3-coder",
            displayName = "Qwen3 Coder",
            badge = "Open-Weight Leader",
            description = "480B MoE tuned for deep repository & code analysis"
        ),
        CodingModelOption(
            id = "deepseek/deepseek-chat",
            displayName = "DeepSeek V3",
            badge = "Best Value",
            description = "High-accuracy debugging & XML patching at low token cost"
        ),
        CodingModelOption(
            id = "qwen/qwen-2.5-coder-32b-instruct",
            displayName = "Qwen 2.5 Coder 32B",
            badge = "Fast Coding",
            description = "Fast, clean syntax generation and manifest edits"
        ),
        CodingModelOption(
            id = "google/gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            badge = "1M Context",
            description = "Massive context window for large AndroidManifest/smali dumps"
        )
    )

    val groqModels: List<CodingModelOption> = listOf(
        CodingModelOption(
            id = AUTO_MODEL_ID,
            displayName = "Auto (Best Fast Coding)",
            badge = "Smart LPU",
            description = "Automatically picks the fastest active coding model on Groq",
            isAuto = true
        ),
        CodingModelOption(
            id = "qwen/qwen3-32b",
            displayName = "Qwen3 32B",
            badge = "Top Coding",
            description = "Strong reasoning & code generation on Groq LPUs"
        ),
        CodingModelOption(
            id = "llama-3.3-70b-versatile",
            displayName = "Llama 3.3 70B Versatile",
            badge = "128K • Reliable",
            description = "Stable flagship (~280 tok/s) for APK & manifest analysis"
        ),
        CodingModelOption(
            id = "deepseek-r1-distill-llama-70b",
            displayName = "DeepSeek R1 Distill 70B",
            badge = "Deep Reasoning",
            description = "Step-by-step Smali control-flow & logic tracing"
        ),
        CodingModelOption(
            id = "qwen-qwq-32b",
            displayName = "Qwen QwQ 32B",
            badge = "Logic & Math",
            description = "Chain-of-thought reasoning for reverse engineering"
        )
    )

    fun modelsFor(provider: AiProvider): List<CodingModelOption> = when (provider) {
        AiProvider.OPENROUTER -> openRouterModels
        AiProvider.GROQ -> groqModels
        AiProvider.GEMINI -> listOf(
            CodingModelOption(
                id = "gemini-2.5-flash",
                displayName = "Gemini 2.5 Flash",
                badge = "Default",
                description = "Keyless cloud inference via Firebase AI Logic",
                isAuto = true
            )
        )
        AiProvider.LOCAL_MEDIAPIPE -> listOf(
            CodingModelOption(
                id = "mediapipe-local",
                displayName = "On-Device .task / .bin",
                badge = "Offline Privacy",
                description = "Runs locally with MediaPipe LlmInference",
                isAuto = true
            )
        )
    }

    fun defaultOptionFor(provider: AiProvider): CodingModelOption {
        return modelsFor(provider).first()
    }

    /**
     * Ordered fallback list when AUTO is selected.
     */
    fun autoFallbackIds(provider: AiProvider): List<String> = when (provider) {
        AiProvider.OPENROUTER -> listOf(
            "anthropic/claude-sonnet-4.5",
            "qwen/qwen3-coder",
            "deepseek/deepseek-chat",
            "qwen/qwen-2.5-coder-32b-instruct",
            "google/gemini-2.5-flash"
        )
        AiProvider.GROQ -> listOf(
            "llama-3.3-70b-versatile",
            "qwen/qwen3-32b",
            "deepseek-r1-distill-llama-70b",
            "qwen-qwq-32b"
        )
        AiProvider.GEMINI -> listOf("gemini-2.5-flash")
        AiProvider.LOCAL_MEDIAPIPE -> listOf("mediapipe-local")
    }
}
