package com.example.data.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai

class GeminiProvider(
    private val modelName: String = DEFAULT_MODEL
) : AiModelProvider {

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        private const val SYSTEM_PROMPT =
            "You are an expert Android reverse-engineering and APK modification assistant. " +
                "Provide concise, accurate guidance on AndroidManifest.xml, resources.arsc, smali patching, and APK signing."
    }

    override suspend fun ask(context: String, question: String): String {
        val prompt = buildString {
            appendLine(SYSTEM_PROMPT)
            appendLine()
            if (context.isNotBlank()) {
                appendLine("Context:")
                appendLine(context)
                appendLine()
            }
            append("Question: ")
            append(question)
        }
        val generativeModel = Firebase.ai.generativeModel(modelName)
        val response = generativeModel.generateContent(prompt)
        return response.text?.takeIf { it.isNotBlank() } ?: "No response from Gemini."
    }
}
