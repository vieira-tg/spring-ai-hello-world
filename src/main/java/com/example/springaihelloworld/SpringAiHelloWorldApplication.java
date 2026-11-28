package com.example.springaihelloworld;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SpringAiHelloWorldApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringAiHelloWorldApplication.class, args);
    }
}
