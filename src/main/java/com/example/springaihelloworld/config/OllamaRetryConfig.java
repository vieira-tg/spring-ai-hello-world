package com.example.springaihelloworld.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryListener;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.core.retry.Retryable;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;

/**
 * Política de retry usada pelo Spring AI nas chamadas ao Ollama.
 *
 * <p>O template padrão do Spring AI faz até 10 retentativas (11 tentativas no total)
 * com backoff exponencial, o que pode deixar a requisição HTTP presa por vários minutos
 * quando o Ollama está parado. Aqui usamos uma política curta e configurável: o objetivo
 * de um hello world é falhar rápido e devolver um erro claro (HTTP 503), não ficar em
 * retry infinito.</p>
 */
@Configuration(proxyBeanMethods = false)
public class OllamaRetryConfig {

    private static final Logger log = LoggerFactory.getLogger(OllamaRetryConfig.class);

    @Bean
    RetryTemplate ollamaRetryTemplate(
            @Value("${app.ai.retry.max-retries:2}") long maxRetries,
            @Value("${app.ai.retry.initial-delay:500ms}") Duration initialDelay,
            @Value("${app.ai.retry.max-delay:3s}") Duration maxDelay) {

        RetryPolicy retryPolicy = RetryPolicy.builder()
                .maxRetries(maxRetries)
                .includes(TransientAiException.class, ResourceAccessException.class)
                .delay(initialDelay)
                .multiplier(2)
                .maxDelay(maxDelay)
                .build();

        RetryTemplate retryTemplate = new RetryTemplate(retryPolicy);
        retryTemplate.setRetryListener(new RetryListener() {
            @Override
            public void onRetryFailure(RetryPolicy policy, Retryable<?> retryable, Throwable throwable) {
                log.warn("Falha temporária ao chamar o Ollama; uma nova tentativa será feita: {}",
                        throwable.getMessage());
            }
        });
        return retryTemplate;
    }
}
