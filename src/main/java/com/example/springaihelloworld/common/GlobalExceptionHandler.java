package com.example.springaihelloworld.common;

import com.example.springaihelloworld.chat.AiResponseException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Converte exceções em respostas {@link ProblemDetail} (RFC 9457), com mensagens
 * claras para os erros mais comuns ao usar o Ollama.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final int MAX_DETAIL_LENGTH = 500;

    private final String ollamaBaseUrl;

    public GlobalExceptionHandler(
            @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String ollamaBaseUrl) {
        this.ollamaBaseUrl = ollamaBaseUrl;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST,
                "Requisição inválida",
                "Um ou mais campos estão inválidos. Corrija-os e tente novamente.",
                request);

        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadableBody(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST,
                "Corpo da requisição inválido",
                "Envie um JSON válido com o campo 'message'.",
                request);
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ProblemDetail handleNotFound(HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND,
                "Recurso não encontrado",
                "A rota solicitada não existe. Consulte o Swagger UI em /swagger-ui.html.",
                request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ProblemDetail handleMethodNotSupported(HttpRequestMethodNotSupportedException exception,
                                           HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.METHOD_NOT_ALLOWED,
                "Método HTTP não suportado",
                "O método " + exception.getMethod() + " não é suportado em " + request.getRequestURI()
                        + ". Use POST com Content-Type: application/json.",
                request);

        Set<HttpMethod> supportedMethods = exception.getSupportedHttpMethods();
        if (supportedMethods != null) {
            problem.setProperty("supportedMethods",
                    supportedMethods.stream().map(HttpMethod::name).toList());
        }
        return problem;
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ProblemDetail handleUnsupportedMediaType(HttpMediaTypeNotSupportedException exception,
                                             HttpServletRequest request) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Tipo de conteúdo não suportado",
                "Envie o corpo da requisição com Content-Type: application/json.",
                request);
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ProblemDetail handleNotAcceptable(HttpMediaTypeNotAcceptableException exception,
                                      HttpServletRequest request) {
        return problem(HttpStatus.NOT_ACCEPTABLE,
                "Tipo de resposta não suportado",
                "Solicite a resposta com Accept: application/json.",
                request);
    }

    @ExceptionHandler(ResourceAccessException.class)
    ProblemDetail handleOllamaUnreachable(ResourceAccessException exception, HttpServletRequest request) {
        log.warn("Não foi possível conectar ao Ollama em {}: {}", ollamaBaseUrl, exception.getMessage());
        ProblemDetail problem = problem(HttpStatus.SERVICE_UNAVAILABLE,
                "Ollama indisponível",
                "Não foi possível conectar ao Ollama em " + ollamaBaseUrl
                        + ". Verifique se o Ollama está instalado e em execução (comando: ollama serve).",
                request);
        problem.setProperty("ollamaBaseUrl", ollamaBaseUrl);
        return problem;
    }

    @ExceptionHandler(TransientAiException.class)
    ProblemDetail handleTransientAiError(TransientAiException exception, HttpServletRequest request) {
        log.warn("Erro transitório ao chamar o Ollama: {}", exception.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE,
                "Ollama temporariamente indisponível",
                "O Ollama não conseguiu concluir a requisição. Tente novamente em alguns instantes.",
                request);
    }

    @ExceptionHandler(RestClientException.class)
    ProblemDetail handleInvalidProviderResponse(RestClientException exception, HttpServletRequest request) {
        log.warn("Resposta inválida ou incompleta do Ollama: {}", exception.getMessage());
        ProblemDetail problem = problem(HttpStatus.BAD_GATEWAY,
                "Resposta inválida do provedor de IA",
                "O Ollama respondeu em um formato inesperado ou incompleto. "
                        + "Verifique a versão do Ollama e o modelo configurado.",
                request);
        problem.setProperty("providerMessage", truncate(exception.getMessage()));
        return problem;
    }

    @ExceptionHandler(NonTransientAiException.class)
    ProblemDetail handleNonTransientAiError(NonTransientAiException exception, HttpServletRequest request) {
        log.warn("Erro retornado pelo Ollama: {}", exception.getMessage());
        ProblemDetail problem = problem(HttpStatus.BAD_GATEWAY,
                "Erro no provedor de IA",
                "O Ollama recusou ou não conseguiu processar a requisição. "
                        + "Confira se o modelo configurado existe e está disponível.",
                request);
        problem.setProperty("providerMessage", truncate(exception.getMessage()));
        return problem;
    }

    @ExceptionHandler(AiResponseException.class)
    ProblemDetail handleEmptyAiResponse(AiResponseException exception, HttpServletRequest request) {
        log.warn("Resposta inválida do provedor de IA: {}", exception.getMessage());
        return problem(HttpStatus.BAD_GATEWAY,
                "Resposta inválida do provedor de IA",
                exception.getMessage(),
                request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Erro inesperado ao processar a requisição", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR,
                "Erro interno",
                "Ocorreu um erro inesperado. Consulte os logs da aplicação para mais detalhes.",
                request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail,
                                         HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= MAX_DETAIL_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_DETAIL_LENGTH - 3) + "...";
    }
}
