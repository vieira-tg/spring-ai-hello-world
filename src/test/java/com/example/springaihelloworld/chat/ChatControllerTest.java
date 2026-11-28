package com.example.springaihelloworld.chat;

import com.example.springaihelloworld.chat.dto.ChatResponseDto;
import com.example.springaihelloworld.chat.dto.TokenUsageDto;
import com.example.springaihelloworld.common.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatControllerTest {

    private static final String ENDPOINT = "/api/v1/chat";

    private ChatService chatService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.chatService = mock(ChatService.class);
        this.mockMvc = MockMvcBuilders
                .standaloneSetup(new ChatController(this.chatService))
                .setControllerAdvice(new GlobalExceptionHandler("http://localhost:11434"))
                .build();
    }

    @Test
    void shouldReturnGeneratedAnswer() throws Exception {
        when(this.chatService.chat("O que é Spring AI?"))
                .thenReturn(new ChatResponseDto(
                        "É um framework para integrar LLMs a aplicações Java.",
                        "gpt-oss:120b-cloud",
                        new TokenUsageDto(10, 20, 30),
                        1500,
                        Instant.parse("2026-11-28T12:00:00Z")));

        this.mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "O que é Spring AI?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("É um framework para integrar LLMs a aplicações Java."))
                .andExpect(jsonPath("$.model").value("gpt-oss:120b-cloud"))
                .andExpect(jsonPath("$.usage.totalTokens").value(30))
                .andExpect(jsonPath("$.latencyMs").value(1500))
                .andExpect(jsonPath("$.answeredAt").value("2026-11-28T12:00:00Z"));
    }

    @Test
    void shouldRejectBlankMessage() throws Exception {
        this.mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.errors.message").value("O campo 'message' é obrigatório."));
    }

    @Test
    void shouldRejectMissingMessage() throws Exception {
        this.mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.errors.message").exists());
    }

    @Test
    void shouldReturn405ForUnsupportedHttpMethod() throws Exception {
        this.mockMvc.perform(put(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "Oi"}
                                """))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.title").value("Método HTTP não suportado"))
                .andExpect(jsonPath("$.supportedMethods[0]").value("POST"));
    }

    @Test
    void shouldReturn415ForUnsupportedContentType() throws Exception {
        this.mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("Olá"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Tipo de conteúdo não suportado"));
    }
}
