package com.example.springaihelloworld.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AiConfig {

    @Bean
    ChatClient chatClient(ChatModel chatModel, AiProperties properties) {
        return ChatClient.builder(chatModel)
                .defaultSystem(properties.systemPrompt())
                .build();
    }
}
