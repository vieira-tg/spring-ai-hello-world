package com.example.springaihelloworld.chat;

public class AiResponseException extends RuntimeException {
    public AiResponseException(String message) {
        super(message);
    }
}
