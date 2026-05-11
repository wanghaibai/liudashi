package com.liudashi.liudashi_agent;

import com.liudashi.liudashi_agent.config.ConversationProperties;
import com.liudashi.liudashi_agent.config.LlmProperties;
import com.liudashi.liudashi_agent.config.LongTermMemoryProperties;
import com.liudashi.liudashi_agent.config.RagProperties;
import com.liudashi.liudashi_agent.config.RedisMemoryUsersToolProperties;
import com.liudashi.liudashi_agent.config.WeatherProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        LlmProperties.class,
        ConversationProperties.class,
        LongTermMemoryProperties.class,
        WeatherProperties.class,
        RagProperties.class,
        RedisMemoryUsersToolProperties.class
})
public class LiudashiAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(LiudashiAgentApplication.class, args);
    }

}
