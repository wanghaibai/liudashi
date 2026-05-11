package com.liudashi.liudashi_pspring.config;

import com.liudashi.liudashi_pspring.tool.RedisMemoryUserListTool;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@ConditionalOnProperty(name = "liudashi.long-term.storage", havingValue = "redis")
public class RedisMemoryUsersToolConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "liudashi.tool.redis-memory-users", name = "enabled", havingValue = "true", matchIfMissing = true)
    RedisMemoryUserListTool redisMemoryUserListTool(StringRedisTemplate redisTemplate) {
        return new RedisMemoryUserListTool(redisTemplate);
    }
}
