package com.liudashi.liudashi_pspring.api;

import com.liudashi.liudashi_pspring.agent.LongTermFactStore;
import com.liudashi.liudashi_pspring.config.LongTermMemoryProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/long-term")
@ConditionalOnProperty(prefix = "liudashi.long-term", name = "expose-read-endpoint", havingValue = "true")
public class LongTermReadController {

    private final LongTermFactStore longTermFactStore;
    private final LongTermMemoryProperties longTermMemoryProperties;

    public LongTermReadController(
            LongTermFactStore longTermFactStore,
            LongTermMemoryProperties longTermMemoryProperties) {
        this.longTermFactStore = longTermFactStore;
        this.longTermMemoryProperties = longTermMemoryProperties;
    }

    @GetMapping("/facts")
    public Map<String, Object> facts(@RequestParam("memoryKey") String memoryKey) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("memoryKey", memoryKey.strip());
        m.put("storage", longTermMemoryProperties.useRedis() ? "redis" : "memory");
        m.put("facts", longTermFactStore.factsForPrompt(memoryKey.strip()));
        return m;
    }
}
