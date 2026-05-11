package com.liudashi.liudashi_agent.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 使用真实模型时提醒配置 API Key，避免静默失败。
 */
@Component
@ConditionalOnProperty(name = "liudashi.mock-llm", havingValue = "false")
public class LlmStartupAdvice implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LlmStartupAdvice.class);

    private final LlmProperties llmProperties;

    public LlmStartupAdvice(LlmProperties llmProperties) {
        this.llmProperties = llmProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        String key = llmProperties.apiKey();
        if (key == null || key.isBlank()) {
            log.warn(
                    "mock-llm=false 但未配置 LLM_API_KEY：当前会走本地 Mock（见 AiModelConfiguration 日志）；"
                            + "通义 DashScope 密钥一般为 sk- 开头，配置后即外呼真实模型。");
        } else {
            log.info("大模型已启用：baseUrl={} model={}", llmProperties.baseUrl(), llmProperties.modelName());
        }
    }
}
