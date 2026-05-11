package com.liudashi.liudashi_pspring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "liudashi.weather")
public record WeatherProperties(Boolean enabled) {

    public boolean effectiveEnabled() {
        return enabled == null || Boolean.TRUE.equals(enabled);
    }
}
