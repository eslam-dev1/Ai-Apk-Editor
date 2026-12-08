package com.example.data.remote

import com.example.data.remote.model.ChatCompletionRequest
import com.example.data.remote.model.ChatCompletionResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface OpenAiCompatibleApiService {

    @POST("chat/completions")
    suspend fun createChatCompletion(
        @Header("Authorization") authorization: String,
        @Header("HTTP-Referer") httpReferer: String? = null,
        @Header("X-Title") appTitle: String? = null,
        @Body request: ChatCompletionRequest
    ): ChatCompletionResponse
}
