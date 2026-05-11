package com.liudashi.liudashi_agent.api;

import com.liudashi.liudashi_agent.agent.FortuneChatService;
import com.liudashi.liudashi_agent.api.dto.ChatLocationHints;
import com.liudashi.liudashi_agent.api.dto.ChatMessageRequest;
import com.liudashi.liudashi_agent.api.dto.ChatMessageResponse;
import com.liudashi.liudashi_agent.config.LlmRuntimeInfo;
import com.liudashi.liudashi_agent.config.LongTermMemoryProperties;
import com.liudashi.liudashi_agent.config.RagProperties;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 与前端对话框对接：一轮用户输入对应一轮助手回复（会话内带上下文见 FortuneChatService）。
 */
@RestController
@RequestMapping("/api")
@Validated
public class ChatController {

    private final FortuneChatService fortuneChatService;
    private final LlmRuntimeInfo llmRuntimeInfo;
    private final LongTermMemoryProperties longTermMemoryProperties;
    private final RagProperties ragProperties;

    public ChatController(
            FortuneChatService fortuneChatService,
            LlmRuntimeInfo llmRuntimeInfo,
            LongTermMemoryProperties longTermMemoryProperties,
            RagProperties ragProperties) {
        this.fortuneChatService = fortuneChatService;
        this.llmRuntimeInfo = llmRuntimeInfo;
        this.longTermMemoryProperties = longTermMemoryProperties;
        this.ragProperties = ragProperties;
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ChatMessageResponse chat(@Valid @RequestBody ChatMessageRequest request) {
        ChatLocationHints hints = new ChatLocationHints(
                request.latitude(), request.longitude(), request.weatherCity());
        String reply = fortuneChatService.reply(request.sessionId(), request.userId(), request.message(), hints);
        return new ChatMessageResponse(reply);
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("status", "ok");
        m.put("llmMode", llmRuntimeInfo.llmMode());
        m.put("longTerm", longTermMemoryProperties.useRedis() ? "redis" : "memory");
        m.put("rag", ragProperties.effectiveEnabled() ? "local-memory" : "off");
        if (llmRuntimeInfo.mockReason() != null) {
            m.put("mockReason", llmRuntimeInfo.mockReason());
        }
        return m;
    }
}
