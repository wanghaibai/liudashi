package com.liudashi.liudashi_agent.agent;

import com.liudashi.liudashi_agent.api.dto.ChatLocationHints;
import com.liudashi.liudashi_agent.config.ConversationProperties;
import com.liudashi.liudashi_agent.rag.LocalRagRetriever;
import com.liudashi.liudashi_agent.weather.OpenMeteoWeatherService;
import org.springframework.beans.factory.ObjectProvider;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FortuneChatServiceTest {

    private static FortuneChatService build(ChatModel chatModel) {
        ConversationProperties props = new ConversationProperties(10, null, null, null);
        LayeredConversationStore store = new LayeredConversationStore(props);
        LongTermFactStore longTerm = new InMemoryLongTermFactStore(props);
        OpenMeteoWeatherService weather = mock(OpenMeteoWeatherService.class);
        when(weather.buildSnippetForModel(anyString(), any())).thenReturn(Optional.empty());
        @SuppressWarnings("unchecked")
        ObjectProvider<LocalRagRetriever> ragProvider = mock(ObjectProvider.class);
        when(ragProvider.getIfAvailable()).thenReturn(null);
        return new FortuneChatService(chatModel, store, longTerm, weather, ragProvider);
    }

    @Test
    void replyDelegatesToChatModel() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.chat(ArgumentMatchers.any(ChatRequest.class)))
                .thenReturn(ChatResponse.builder().aiMessage(AiMessage.from("模拟命理回复")).build());

        FortuneChatService service = build(chatModel);
        assertThat(service.reply("sess1", null, "你好", ChatLocationHints.EMPTY)).isEqualTo("模拟命理回复");
    }

    @Test
    void resetClearsWithoutCallingModel() {
        ChatModel chatModel = mock(ChatModel.class);
        FortuneChatService service = build(chatModel);

        assertThat(service.reply("s", null, "清空", ChatLocationHints.EMPTY)).contains("已清空");
    }

    @Test
    void rememberLineWritesLongTermWhenUserIdPresent() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.chat(ArgumentMatchers.any(ChatRequest.class)))
                .thenReturn(ChatResponse.builder().aiMessage(AiMessage.from("好的")).build());

        FortuneChatService service = build(chatModel);
        assertThat(service.reply("s1", "u1", "记住：我属鼠", ChatLocationHints.EMPTY)).isEqualTo("好的");
        assertThat(service.reply("s2", "u1", "还记得我属相吗", ChatLocationHints.EMPTY)).isEqualTo("好的");
    }

    @Test
    void rememberWithoutUserIdUsesSessionIdSoSecondTurnSeesFact() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.chat(ArgumentMatchers.any(ChatRequest.class)))
                .thenReturn(ChatResponse.builder().aiMessage(AiMessage.from("ok")).build());

        FortuneChatService service = build(chatModel);
        service.reply("sess-x", null, "记住 我住杭州", ChatLocationHints.EMPTY);
        service.reply("sess-x", null, "随便聊聊", ChatLocationHints.EMPTY);

        ArgumentCaptor<ChatRequest> cap = ArgumentCaptor.forClass(ChatRequest.class);
        verify(chatModel, times(2)).chat(cap.capture());
        List<dev.langchain4j.data.message.ChatMessage> second = cap.getAllValues().get(1).messages();
        boolean hasLongTerm = second.stream()
                .filter(SystemMessage.class::isInstance)
                .map(SystemMessage.class::cast)
                .anyMatch(sm -> sm.text().contains("我住杭州"));
        assertThat(hasLongTerm).isTrue();
    }
}
