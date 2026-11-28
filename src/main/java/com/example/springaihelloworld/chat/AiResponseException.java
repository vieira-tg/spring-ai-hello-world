package com.example.springaihelloworld.chat;

/**
 * Lançada quando o provedor de IA retorna uma resposta vazia ou sem conteúdo utilizável.
 */
public class AiResponseException extends RuntimeException {

    public AiResponseException(String message) {
        super(message);
    }
}
