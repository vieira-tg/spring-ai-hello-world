package com.example.springaihelloworld.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "ChatResponse", description = "Resposta gerada pela LLM")
public record ChatResponseDto(
        @Schema(description = "Texto gerado pela LLM", example = "Spring AI é um framework que simplifica a integração de aplicações Java com modelos de IA.")
        String answer,

        @Schema(description = "Modelo utilizado", example = "llama3.2:1b")
        String model,

        @Schema(description = "Consumo de tokens da chamada")
        TokenUsageDto usage,

        @Schema(description = "Latência da chamada em milissegundos", example = "1842")
        long latencyMs,

        @Schema(description = "Instante da resposta em UTC", example = "2026-11-28T14:30:00Z")
        Instant answeredAt) {
}
