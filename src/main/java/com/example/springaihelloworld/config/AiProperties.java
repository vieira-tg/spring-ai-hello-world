package com.example.springaihelloworld.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configurações de comportamento da aplicação (independentes do provedor de LLM).
 *
 * @param systemPrompt instrução de sistema enviada em todas as conversas
 */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        @DefaultValue("Você é um assistente útil, cordial e direto. Responda em português do Brasil, "
                + "a menos que o usuário peça outro idioma. Seja conciso e não invente informações.")
        String systemPrompt) {
}
