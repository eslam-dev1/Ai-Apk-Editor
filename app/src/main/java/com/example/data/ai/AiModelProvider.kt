package com.example.data.ai

interface AiModelProvider {
    suspend fun ask(context: String, question: String): String
}
