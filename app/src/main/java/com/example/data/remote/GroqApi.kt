package com.example.data.remote

import com.example.data.ai.AiModelProvider
import com.example.data.ai.CodingModelCatalog
import com.example.data.model.LogLevel
import com.example.data.repository.AiProvider
import com.example.data.repository.LogRepository
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CancellationException
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

data class GroqRequest(
    @SerializedName("model")
    val model: String,
    @SerializedName("messages")
    val messages: List<GroqMessage>
)

data class GroqMessage(
    @SerializedName("role")
    val role: String,
    @SerializedName("content")
    val content: String
)

data class GroqResponse(
    @SerializedName("choices")
    val choices: List<GroqChoice> = emptyList()
)

data class GroqChoice(
    @SerializedName("message")
    val message: GroqMessage
)

interface GroqApi {
    @POST("openai/v1/chat/completions")
    @Headers("Content-Type: application/json")
    suspend fun chat(
        @Header("Authorization") auth: String,
        @Body request: GroqRequest
    ): GroqResponse
}

class GroqProvider(
    private val apiKey: String
) : AiModelProvider {
    companion object {
        const val DEFAULT_MODEL = "llama-3.3-70b-versatile"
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
            CodingModelCatalog.autoFallbackIds(AiProvider.GROQ)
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
                LogRepository.log("Groq requesting model: $candidateModel", LogLevel.INFO)
                val response = AiCloudClientFactory.groqApi.chat(
                    auth = "Bearer $apiKey",
                    request = GroqRequest(
                        model = candidateModel,
                        messages = listOf(
                            GroqMessage(role = "system", content = SYSTEM_PROMPT),
                            GroqMessage(role = "user", content = userContent)
                        )
                    )
                )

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
                        "Groq fallback from $candidateModel (${t.localizedMessage ?: "error"})…",
                        LogLevel.WARN
                    )
                }
            }
        }

        throw lastError ?: IllegalStateException("No Groq coding model could fulfill the request.")
    }
}
