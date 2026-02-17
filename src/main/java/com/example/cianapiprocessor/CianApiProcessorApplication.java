package com.example.cianapiprocessor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.web.client.RestTemplate;

@SpringBootApplication
@ComponentScan(basePackages = "com.example.cianapiprocessor")
@EntityScan(basePackages = "com.example.cianapiprocessor.model")
public class CianApiProcessorApplication {
    public static void main(String[] args) {
        SpringApplication.run(CianApiProcessorApplication.class, args);
    }
    
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
} 