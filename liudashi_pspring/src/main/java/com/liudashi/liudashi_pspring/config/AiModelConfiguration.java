package com.liudashi.liudashi_pspring.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class AiModelConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AiModelConfiguration.class);

    @Bean
    LlmRuntimeInfo llmRuntimeInfo(
            @Value("${liudashi.mock-llm:false}") boolean mockLlm,
            LlmProperties llmProperties) {
        if (mockLlm) {
            return LlmRuntimeInfo.explicitMock();
        }
        String key = llmProperties.apiKey();
        if (key == null || key.isBlank()) {
            return LlmRuntimeInfo.missingKeyMock();
        }
        return LlmRuntimeInfo.live();
    }

    @Bean
    @Primary
    ChatModel chatModel(LlmProperties llmProperties, LlmRuntimeInfo runtime) {
        if (!runtime.isLive()) {
            if ("EXPLICIT_MOCK_LLM".equals(runtime.mockReason())) {
                log.info("liudashi.mock-llm=true，使用本地 Mock，不请求外网大模型。");
            } else {
                log.warn(
                        "未读取到有效 LLM API Key（环境变量 LLM_API_KEY 或配置 liudashi.llm.api-key），使用本地 Mock；"
                                + "在运行 Java 的环境中设置 sk- 密钥并重启后将外呼 {} / {}",
                        llmProperties.baseUrl(),
                        llmProperties.modelName());
            }
            return new MockEchoChatModel();
        }
        log.info("大模型外呼已启用：baseUrl={} model={}", llmProperties.baseUrl(), llmProperties.modelName());
        String key = llmProperties.apiKey();
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(llmProperties.baseUrl())
                .apiKey(key)
                .build();
        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(llmProperties.modelName())
                        .build())
                .build();
    }
}
