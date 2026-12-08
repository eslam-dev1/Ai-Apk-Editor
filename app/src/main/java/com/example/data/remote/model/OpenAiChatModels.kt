package com.example.data.remote.model

import com.google.gson.annotations.SerializedName

data class ChatCompletionRequest(
    @SerializedName("model")
    val model: String,
    @SerializedName("messages")
    val messages: List<ChatMessageDto>,
    @SerializedName("temperature")
    val temperature: Double = 0.4,
    @SerializedName("max_tokens")
    val maxTokens: Int = 1024
)

data class ChatMessageDto(
    @SerializedName("role")
    val role: String,
    @SerializedName("content")
    val content: String
)

data class ChatCompletionResponse(
    @SerializedName("id")
    val id: String? = null,
    @SerializedName("choices")
    val choices: List<ChatChoiceDto> = emptyList(),
    @SerializedName("error")
    val error: ApiErrorDto? = null
)

data class ChatChoiceDto(
    @SerializedName("index")
    val index: Int = 0,
    @SerializedName("message")
    val message: ChatMessageDto? = null
)

data class ApiErrorDto(
    @SerializedName("message")
    val message: String? = null,
    @SerializedName("type")
    val type: String? = null
)
