package com.liudashi.liudashi_agent.config;

import com.liudashi.liudashi_agent.agent.InMemoryLongTermFactStore;
import com.liudashi.liudashi_agent.agent.LongTermFactStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LongTermStorageConfiguration {

    /**
     * 与 {@link RedisLongTermClientConfiguration} 互斥：仅非 redis 时注册，避免两个 {@link LongTermFactStore}。
     */
    @Bean
    @ConditionalOnProperty(
            prefix = "liudashi.long-term",
            name = "storage",
            havingValue = "memory",
            matchIfMissing = true)
    LongTermFactStore inMemoryLongTermFactStore(ConversationProperties conversationProperties) {
        return new InMemoryLongTermFactStore(conversationProperties);
    }
}
