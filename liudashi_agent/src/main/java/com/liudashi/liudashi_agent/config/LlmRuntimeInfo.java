package com.liudashi.liudashi_agent.config;

/**
 * 启动时确定的大模型接入方式，供 /api/health 与日志一致展示。
 */
public record LlmRuntimeInfo(String llmMode, String mockReason) {

    public static LlmRuntimeInfo explicitMock() {
        return new LlmRuntimeInfo("mock", "EXPLICIT_MOCK_LLM");
    }

    public static LlmRuntimeInfo missingKeyMock() {
        return new LlmRuntimeInfo("mock", "MISSING_API_KEY");
    }

    public static LlmRuntimeInfo live() {
        return new LlmRuntimeInfo("live", null);
    }

    public boolean isLive() {
        return "live".equals(llmMode);
    }
}
