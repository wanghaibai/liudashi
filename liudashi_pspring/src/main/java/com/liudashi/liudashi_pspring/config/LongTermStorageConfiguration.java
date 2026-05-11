package com.liudashi.liudashi_pspring.config;

import com.liudashi.liudashi_pspring.agent.InMemoryLongTermFactStore;
import com.liudashi.liudashi_pspring.agent.LongTermFactStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LongTermStorageConfiguration {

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
