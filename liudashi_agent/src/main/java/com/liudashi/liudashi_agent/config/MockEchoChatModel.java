package com.liudashi.liudashi_agent.config;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.List;

/**
 * 本地调试：不调用外网大模型，直接回显用户内容，便于先打通飞书收发链路。
 */
public final class MockEchoChatModel implements ChatModel {

    @Override
    public ChatResponse doChat(ChatRequest chatRequest) {
        List<ChatMessage> messages = chatRequest.messages();
        String userText = "";
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage m = messages.get(i);
            if (m instanceof UserMessage um) {
                userText = um.singleText();
                break;
            }
        }
        String reply = "[mock 未调真实模型] 你说：" + userText;
        return ChatResponse.builder().aiMessage(AiMessage.from(reply)).build();
    }
}
