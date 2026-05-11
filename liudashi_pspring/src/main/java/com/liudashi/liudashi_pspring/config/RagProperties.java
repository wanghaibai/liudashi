package com.liudashi.liudashi_pspring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "liudashi.rag")
public record RagProperties(Boolean enabled, Integer maxResults, Double minScore) {

    public boolean effectiveEnabled() {
        return enabled == null || Boolean.TRUE.equals(enabled);
    }

    public int effectiveMaxResults() {
        if (maxResults == null || maxResults < 1) {
            return 4;
        }
        return maxResults;
    }

    public double effectiveMinScore() {
        if (minScore == null || minScore < 0 || minScore > 1) {
            return 0.45;
        }
        return minScore;
    }
}
