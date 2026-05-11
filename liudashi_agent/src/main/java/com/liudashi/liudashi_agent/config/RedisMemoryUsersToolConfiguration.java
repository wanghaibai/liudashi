package com.liudashi.liudashi_agent.config;

import com.liudashi.liudashi_agent.tool.RedisMemoryUserListTool;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 仅在长期记忆走 Redis 且未关闭开关时注册 {@link RedisMemoryUserListTool}。
 */
@Configuration
@ConditionalOnProperty(name = "liudashi.long-term.storage", havingValue = "redis")
public class RedisMemoryUsersToolConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "liudashi.tool.redis-memory-users", name = "enabled", havingValue = "true", matchIfMissing = true)
    public RedisMemoryUserListTool redisMemoryUserListTool(StringRedisTemplate redisTemplate) {
        return new RedisMemoryUserListTool(redisTemplate);
    }
}
