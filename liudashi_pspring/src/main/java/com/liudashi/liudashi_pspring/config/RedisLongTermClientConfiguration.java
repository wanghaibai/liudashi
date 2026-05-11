package com.liudashi.liudashi_pspring.config;

import com.liudashi.liudashi_pspring.agent.LongTermFactStore;
import com.liudashi.liudashi_pspring.agent.RedisLongTermFactStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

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
