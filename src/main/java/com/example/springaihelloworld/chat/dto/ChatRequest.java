package com.example.springaihelloworld.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo da requisição de chat.
 *
 * @param message prompt que será enviado à LLM
 */
@Schema(name = "ChatRequest", description = "Prompt enviado para a LLM")
public record ChatRequest(

        @NotBlank(message = "O campo 'message' é obrigatório.")
        @Size(min = 1, max = 4000, message = "O campo 'message' deve ter entre 1 e 4000 caracteres.")
        @Schema(
                description = "Texto do prompt. Não pode ser vazio e deve ter no máximo 4000 caracteres.",
                example = "Explique em uma frase o que é Spring AI.",
                requiredMode = Schema.RequiredMode.REQUIRED,
                minLength = 1,
                maxLength = 4000)
        String message) {
}
