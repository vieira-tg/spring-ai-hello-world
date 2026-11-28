package com.example.springaihelloworld.chat;

import com.example.springaihelloworld.chat.dto.ChatResponseDto;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    private final ChatModel chatModel = mock(ChatModel.class);

    @Test
    void shouldReturnAnswerWithUsageAndModel() {
        ChatResponse aiResponse = new ChatResponse(
                List.of(new Generation(new AssistantMessage("Spring AI simplifica o uso de LLMs em Java."))),
                ChatResponseMetadata.builder()
                        .usage(new DefaultUsage(12, 8))
                        .build());

        when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(this.chatModel.call(any(Prompt.class))).thenReturn(aiResponse);

        ChatService service = new ChatService(
                org.springframework.ai.chat.client.ChatClient.builder(this.chatModel).build(),
                "gpt-oss:120b-cloud");

        ChatResponseDto response = service.chat("O que é Spring AI?");

        assertThat(response.answer()).isEqualTo("Spring AI simplifica o uso de LLMs em Java.");
        assertThat(response.model()).isEqualTo("gpt-oss:120b-cloud");
        assertThat(response.usage().promptTokens()).isEqualTo(12);
        assertThat(response.usage().completionTokens()).isEqualTo(8);
        assertThat(response.usage().totalTokens()).isEqualTo(20);
        assertThat(response.latencyMs()).isGreaterThanOrEqualTo(0);
        assertThat(response.answeredAt()).isNotNull();
    }

    @Test
    void shouldFailWhenModelReturnsNoGeneration() {
        when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(this.chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of()));

        ChatService service = new ChatService(
                org.springframework.ai.chat.client.ChatClient.builder(this.chatModel).build(),
                "test-model");

        assertThatThrownBy(() -> service.chat("Oi"))
                .isInstanceOf(AiResponseException.class)
                .hasMessageContaining("não retornou uma resposta");
    }

    @Test
    void shouldFailWhenModelReturnsBlankAnswer() {
        ChatResponse aiResponse = new ChatResponse(
                List.of(new Generation(new AssistantMessage("   "))),
                ChatResponseMetadata.builder()
                        .usage(new DefaultUsage(5, 1))
                        .build());

        when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(this.chatModel.call(any(Prompt.class))).thenReturn(aiResponse);

        ChatService service = new ChatService(
                org.springframework.ai.chat.client.ChatClient.builder(this.chatModel).build(),
                "test-model");

        assertThatThrownBy(() -> service.chat("Oi"))
                .isInstanceOf(AiResponseException.class)
                .hasMessageContaining("resposta vazia");
    }
}
