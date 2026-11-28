package com.example.springaihelloworld.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadados exibidos no Swagger UI e no documento OpenAPI.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    OpenAPI chatOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring AI Hello World API")
                        .version("v1")
                        .description("""
                                API de exemplo que envia prompts para uma LLM via Spring AI e Ollama.

                                Esta aplicação não possui tela: use o Swagger UI para testar o endpoint
                                `POST /api/v1/chat`. O Ollama precisa estar instalado e em execução,
                                com o modelo configurado disponível, para que as chamadas funcionem.
                                """)
                        .contact(new Contact()
                                .name("Spring AI Hello World")
                                .url("https://spring.io/projects/spring-ai")));
    }
}
