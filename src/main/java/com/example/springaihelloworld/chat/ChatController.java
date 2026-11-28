package com.example.springaihelloworld.chat;

import com.example.springaihelloworld.chat.dto.ChatRequest;
import com.example.springaihelloworld.chat.dto.ChatResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint HTTP de chat. A aplicação não possui interface gráfica própria: os prompts
 * podem ser enviados pelo Swagger UI, por curl ou por qualquer cliente HTTP.
 */
@RestController
@RequestMapping(path = "/api/v1/chat", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Chat", description = "Envio de prompts para a LLM configurada no Ollama")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Envia um prompt para a LLM",
            description = """
                    Envia uma mensagem para o modelo configurado em `spring.ai.ollama.chat.model`.
                    A chamada é síncrona: a resposta HTTP só retorna quando a LLM terminar de gerar o texto.
                    O Ollama precisa estar instalado e em execução para que esta operação funcione.
                    """)
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Resposta gerada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Prompt inválido (vazio ou maior que 4000 caracteres)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "502", description = "O Ollama respondeu com erro ou retornou resposta vazia",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "503", description = "Ollama indisponível ou tempo de resposta esgotado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ChatResponseDto chat(@Valid @RequestBody ChatRequest request) {
        return this.chatService.chat(request.message());
    }
}
