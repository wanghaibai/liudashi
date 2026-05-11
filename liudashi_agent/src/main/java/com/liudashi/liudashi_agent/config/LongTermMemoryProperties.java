package com.liudashi.liudashi_agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "liudashi.long-term")
public record LongTermMemoryProperties(
        /** memory（默认）或 redis */
        String storage,
        /** Redis 模式下 key 过期天数，每次写入会刷新 */
        Integer redisTtlDays,
        /** 为 true 时注册只读调试接口，核对长期记忆是否写入 */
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
