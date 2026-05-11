package com.liudashi.liudashi_pspring.config;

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
