package com.example.springaihelloworld.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Contagem de tokens reportada pelo Ollama.
 *
 * @param promptTokens     tokens consumidos pelo prompt
 * @param completionTokens tokens gerados na resposta
 * @param totalTokens      soma dos tokens de prompt e resposta
 */
@Schema(name = "TokenUsage", description = "Consumo de tokens da chamada à LLM")
public record TokenUsageDto(
        int promptTokens,
        int completionTokens,
        int totalTokens) {
}
