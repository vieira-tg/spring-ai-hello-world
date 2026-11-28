package com.example.springaihelloworld.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cria o {@link ChatClient} usado pela aplicação.
 *
 * <p>O {@code ChatClient} é a API de alto nível do Spring AI: ele monta o prompt,
 * aplica o system prompt padrão e delega a chamada ao {@code ChatModel} configurado
 * (no nosso caso, o {@code OllamaChatModel}).</p>
 */
@Configuration(proxyBeanMethods = false)
public class AiConfig {

    @Bean
    ChatClient chatClient(ChatModel chatModel, AiProperties properties) {
        return ChatClient.builder(chatModel)
                .defaultSystem(properties.systemPrompt())
                .build();
    }
}
