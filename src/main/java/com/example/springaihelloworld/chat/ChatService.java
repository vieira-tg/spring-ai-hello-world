package com.example.springaihelloworld.chat;

import com.example.springaihelloworld.chat.dto.ChatResponseDto;
import com.example.springaihelloworld.chat.dto.TokenUsageDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatClient chatClient;
    private final String model;

    public ChatService(ChatClient chatClient,
                       @Value("${spring.ai.ollama.chat.model:llama3.2:1b}") String model) {
        this.chatClient = chatClient;
        this.model = model;
    }

    public ChatResponseDto chat(String message) {
        long startedAt = System.nanoTime();
        log.debug("Enviando prompt para o modelo '{}' ({} caracteres)", model, message.length());

        ChatResponse response = this.chatClient.prompt()
                .user(message)
                .call()
                .chatResponse();

        if (response == null || response.getResult() == null
                || response.getResult().getOutput() == null) {
            throw new AiResponseException("O modelo não retornou uma resposta.");
        }

        String answer = response.getResult().getOutput().getText();
        if (answer == null || answer.isBlank()) {
            throw new AiResponseException("O modelo retornou uma resposta vazia.");
        }

        long latencyMs = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
        TokenUsageDto usage = toTokenUsage(response.getMetadata() != null
                ? response.getMetadata().getUsage()
                : null);

        log.info("Resposta do modelo '{}' em {} ms ({} tokens)", model, latencyMs, usage.totalTokens());

        return new ChatResponseDto(answer, model, usage, latencyMs, Instant.now());
    }

    private static TokenUsageDto toTokenUsage(Usage usage) {
        if (usage == null) {
            return new TokenUsageDto(0, 0, 0);
        }

        int promptTokens = usage.getPromptTokens() != null ? usage.getPromptTokens() : 0;
        int completionTokens = usage.getCompletionTokens() != null ? usage.getCompletionTokens() : 0;
        int totalTokens = usage.getTotalTokens() != null ? usage.getTotalTokens() : promptTokens + completionTokens;
        return new TokenUsageDto(promptTokens, completionTokens, totalTokens);
    }
}
