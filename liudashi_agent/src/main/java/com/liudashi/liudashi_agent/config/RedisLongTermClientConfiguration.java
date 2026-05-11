package com.liudashi.liudashi_agent.config;

import com.liudashi.liudashi_agent.agent.LongTermFactStore;
import com.liudashi.liudashi_agent.agent.RedisLongTermFactStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 使用 Spring Boot 自动配置的 {@link StringRedisTemplate}（需可连上 {@code spring.data.redis}）。
 */
@Configuration
@ConditionalOnProperty(name = "liudashi.long-term.storage", havingValue = "redis")
public class RedisLongTermClientConfiguration {

    @Bean
    LongTermFactStore redisLongTermFactStore(
            StringRedisTemplate redisTemplate,
            ConversationProperties conversationProperties,
            LongTermMemoryProperties longTermMemoryProperties) {
        return new RedisLongTermFactStore(
                redisTemplate,
                conversationProperties.effectiveLongTermMaxFacts(),
                longTermMemoryProperties.effectiveRedisTtlDays());
    }
}
