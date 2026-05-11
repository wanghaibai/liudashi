package com.liudashi.liudashi_agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@link com.liudashi.liudashi_agent.tool.RedisMemoryUserListTool} 开关；生产环境若不需要列出用户可关闭。
 */
@ConfigurationProperties(prefix = "liudashi.tool.redis-memory-users")
public class RedisMemoryUsersToolProperties {

    /**
     * 为 false 时不注册「列出 Redis 长期记忆用户」工具 Bean。
     */
    private boolean enabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
