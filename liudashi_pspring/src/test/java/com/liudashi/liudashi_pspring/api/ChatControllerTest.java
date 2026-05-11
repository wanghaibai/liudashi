package com.liudashi.liudashi_pspring.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/health 返回 ok")
    void healthOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.llmMode").value("mock"))
                .andExpect(jsonPath("$.mockReason").value("EXPLICIT_MOCK_LLM"))
                .andExpect(jsonPath("$.longTerm").value("memory"))
                .andExpect(jsonPath("$.rag").value("off"))
                .andExpect(jsonPath("$.framework").value("spring-ai"));
    }

    @Test
    @DisplayName("POST /api/chat 成功返回 reply（test 配置为 mock 模型）")
    void chatReturnsMockReply() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"s1\",\"message\":\"你好\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value(containsString("mock")));
    }

    @Test
    @DisplayName("POST /api/chat 缺少或空白 sessionId 应 400")
    void chatRejectsBlankSessionId() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"  \",\"message\":\"你好\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/chat 空白 message 应 400")
    void chatRejectsBlankMessage() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"u1\",\"message\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("同一 sessionId 连续两次对话均成功")
    void chatSameSessionTwice() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"round-trip\",\"message\":\"第一句\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").exists());
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"round-trip\",\"message\":\"第二句\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").exists());
    }
}
