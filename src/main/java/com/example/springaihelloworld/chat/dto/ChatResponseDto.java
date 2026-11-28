package com.example.springaihelloworld.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Resposta de uma chamada de chat.
 *
 * @param answer     texto gerado pela LLM
 * @param model      modelo usado na chamada
 * @param usage      consumo de tokens (zeros quando o provedor não informa)
 * @param latencyMs  tempo total da chamada em milissegundos
 * @param answeredAt instante em que a resposta foi produzida
 */
@Schema(name = "ChatResponse", description = "Resposta gerada pela LLM")
public record ChatResponseDto(
        @Schema(description = "Texto gerado pela LLM", example = "Spring AI é um framework que simplifica a integração de aplicações Java com modelos de IA.")
        String answer,

        @Schema(description = "Modelo utilizado", example = "gpt-oss:120b-cloud")
        String model,

        @Schema(description = "Consumo de tokens da chamada")
        TokenUsageDto usage,

        @Schema(description = "Latência da chamada em milissegundos", example = "1842")
        long latencyMs,

        @Schema(description = "Instante da resposta em UTC", example = "2026-11-28T14:30:00Z")
        Instant answeredAt) {
}
