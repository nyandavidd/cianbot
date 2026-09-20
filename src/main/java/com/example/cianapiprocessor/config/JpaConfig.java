package com.example.cianapiprocessor.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EnableJpaRepositories(basePackages = "com.example.cianapiprocessor.repository")
public class JpaConfig {
}
