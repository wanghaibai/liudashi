package com.liudashi.liudashi_pspring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "liudashi.long-term")
public record LongTermMemoryProperties(
        String storage,
        Integer redisTtlDays,
        Boolean exposeReadEndpoint
) {

    public boolean exposeReadEndpointEnabled() {
        return Boolean.TRUE.equals(exposeReadEndpoint);
    }

    public boolean useRedis() {
        return storage != null && "redis".equalsIgnoreCase(storage.strip());
    }

    public int effectiveRedisTtlDays() {
        if (redisTtlDays == null || redisTtlDays < 1) {
            return 30;
        }
        return redisTtlDays;
    }
}
