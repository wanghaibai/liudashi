package com.liudashi.liudashi_pspring.config;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

/**
 * 本地调试：不调用外网大模型，与 liudashi_agent 行为一致。
 */
public final class MockEchoChatModel implements ChatModel {

    @Override
    public ChatResponse call(Prompt prompt) {
        String userText = "";
        List<Message> instructions = prompt.getInstructions();
        for (int i = instructions.size() - 1; i >= 0; i--) {
            Message m = instructions.get(i);
            if (m instanceof UserMessage) {
                userText = m.getText();
                break;
            }
        }
        String reply = "[mock 未调真实模型] 你说：" + userText;
        return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(reply))))
                .build();
    }
}
