package com.liudashi.liudashi_pspring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "liudashi.llm")
public record LlmProperties(
        String apiKey,
        String baseUrl,
        String modelName
) {
}
