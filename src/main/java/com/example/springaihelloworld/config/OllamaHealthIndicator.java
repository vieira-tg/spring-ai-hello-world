package com.example.springaihelloworld.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Expõe no Actuator se o Ollama está acessível em {@code /actuator/health}.
 *
 * <p>É útil porque o Ollama é uma dependência externa obrigatória: se ele estiver
 * parado, o health check fica {@code DOWN} e a API responde 503 nas chamadas de chat.</p>
 */
@Component
public class OllamaHealthIndicator implements HealthIndicator {

    private final String baseUrl;
    private final RestClient restClient;

    public OllamaHealthIndicator(
            @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String baseUrl) {
        this.baseUrl = baseUrl;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public Health health() {
        try {
            this.restClient.get()
                    .uri("/api/tags")
                    .retrieve()
                    .toBodilessEntity();
            return Health.up()
                    .withDetail("baseUrl", this.baseUrl)
                    .build();
        }
        catch (Exception exception) {
            return Health.down()
                    .withDetail("baseUrl", this.baseUrl)
                    .withDetail("error", exception.getMessage())
                    .build();
        }
    }
}
