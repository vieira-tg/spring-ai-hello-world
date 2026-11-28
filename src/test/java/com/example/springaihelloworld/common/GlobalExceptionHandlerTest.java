package com.example.springaihelloworld.common;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler("http://localhost:11434");

    @Test
    void shouldMapOllamaConnectionFailureTo503() {
        ProblemDetail problem = this.handler.handleOllamaUnreachable(
                new ResourceAccessException("Connection refused"),
                new MockHttpServletRequest("POST", "/api/v1/chat"));

        assertThat(problem.getStatus()).isEqualTo(503);
        assertThat(problem.getTitle()).isEqualTo("Ollama indisponível");
        assertThat(problem.getDetail()).contains("ollama serve");
        assertThat(problem.getProperties()).containsEntry("ollamaBaseUrl", "http://localhost:11434");
    }

    @Test
    void shouldMapUnknownRouteTo404() {
        ProblemDetail problem = this.handler.handleNotFound(
                new MockHttpServletRequest("GET", "/nao-existe"));

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getTitle()).isEqualTo("Recurso não encontrado");
    }

    @Test
    void shouldMapUnsupportedAcceptHeaderTo406() {
        ProblemDetail problem = this.handler.handleNotAcceptable(
                mock(HttpMediaTypeNotAcceptableException.class),
                new MockHttpServletRequest("POST", "/api/v1/chat"));

        assertThat(problem.getStatus()).isEqualTo(406);
        assertThat(problem.getTitle()).isEqualTo("Tipo de resposta não suportado");
    }

    @Test
    void shouldMapInvalidProviderResponseTo502() {
        ProblemDetail problem = this.handler.handleInvalidProviderResponse(
                new RestClientException("Error while extracting response"),
                new MockHttpServletRequest("POST", "/api/v1/chat"));

        assertThat(problem.getStatus()).isEqualTo(502);
        assertThat(problem.getTitle()).isEqualTo("Resposta inválida do provedor de IA");
        assertThat(problem.getProperties()).containsKey("providerMessage");
    }
}
