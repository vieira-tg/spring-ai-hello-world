package com.example.springaihelloworld.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "TokenUsage", description = "Consumo de tokens da chamada à LLM")
public record TokenUsageDto(
        int promptTokens,
        int completionTokens,
        int totalTokens) {
}
