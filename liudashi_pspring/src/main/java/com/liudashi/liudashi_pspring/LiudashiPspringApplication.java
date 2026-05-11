package com.liudashi.liudashi_pspring;

import com.liudashi.liudashi_pspring.config.ConversationProperties;
import com.liudashi.liudashi_pspring.config.LlmProperties;
import com.liudashi.liudashi_pspring.config.LongTermMemoryProperties;
import com.liudashi.liudashi_pspring.config.RagProperties;
import com.liudashi.liudashi_pspring.config.RedisMemoryUsersToolProperties;
import com.liudashi.liudashi_pspring.config.WeatherProperties;
import org.springframework.ai.model.openai.autoconfigure.OpenAiAudioSpeechAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(exclude = OpenAiAudioSpeechAutoConfiguration.class)
@EnableConfigurationProperties({
        LlmProperties.class,
        ConversationProperties.class,
        LongTermMemoryProperties.class,
        WeatherProperties.class,
        RagProperties.class,
        RedisMemoryUsersToolProperties.class
})
public class LiudashiPspringApplication {

    public static void main(String[] args) {
        SpringApplication.run(LiudashiPspringApplication.class, args);
    }
}
