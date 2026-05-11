package com.liudashi.liudashi_pspring.agent;

import com.liudashi.liudashi_pspring.api.dto.ChatLocationHints;
import com.liudashi.liudashi_pspring.rag.LocalRagRetriever;
import com.liudashi.liudashi_pspring.weather.OpenMeteoWeatherService;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class FortuneChatService {

    private static final SystemMessage SYSTEM = new SystemMessage(
            "你是「刘大师」命理助手，语气稳重友善。请说明推算仅供娱乐与文化参考，不构成医学、法律或投资建议。"
                    + "若用户提出八字、塔罗等专业请求，可给出思路性解读并提示需提供的信息（如出生年月日时或抽牌结果）。"
                    + "请结合上文与用户一问一答，保持连贯；用户若更换话题可先发送「清空」重新开始。"
                    + "若系统提供长期记忆条目，请自然运用，不要逐条复读。"
                    + "若系统提供实时天气摘录，可简要转述并提醒用户以气象台或官方预报为准。"
                    + "若系统提供知识库向量检索摘录，请优先依据摘录回答与摘录相关的问题；摘录不足时不要臆造。");

    private static final Set<String> SESSION_RESET_MARKERS = Set.of(
            "清空", "清空会话", "重置", "重置对话", "清除上下文", "/clear", "clear"
    );

    private static final Pattern REMEMBER_LINE = Pattern.compile("(?is)^\\s*(记住|记忆)\\s*[:：]?\\s*(.+)$");

    private final ChatModel chatModel;
    private final LayeredConversationStore layeredConversationStore;
    private final LongTermFactStore longTermFactStore;
    private final OpenMeteoWeatherService openMeteoWeatherService;
    private final Optional<LocalRagRetriever> ragRetriever;

    public FortuneChatService(
            ChatModel chatModel,
            LayeredConversationStore layeredConversationStore,
            LongTermFactStore longTermFactStore,
            OpenMeteoWeatherService openMeteoWeatherService,
            ObjectProvider<LocalRagRetriever> ragRetrieverProvider) {
        this.chatModel = chatModel;
        this.layeredConversationStore = layeredConversationStore;
        this.longTermFactStore = longTermFactStore;
        this.openMeteoWeatherService = openMeteoWeatherService;
        this.ragRetriever = Optional.ofNullable(ragRetrieverProvider.getIfAvailable());
    }

    public String reply(String sessionId, String userId, String userText, ChatLocationHints locationHints) {
        String trimmed = userText.strip();
        if (SESSION_RESET_MARKERS.contains(trimmed)) {
            layeredConversationStore.clear(sessionId);
            return "好的，已清空本轮对话，我们可以从下一个问题开始。";
        }

        String memKey = memoryUserKey(userId, sessionId);
        var remember = REMEMBER_LINE.matcher(trimmed);
        if (remember.matches()) {
            String fact = remember.group(2).strip();
            if (!fact.isEmpty() && !memKey.isEmpty()) {
                longTermFactStore.addFact(memKey, fact);
            }
        }

        List<Message> messages = new ArrayList<>();
        messages.add(SYSTEM);

        ragRetriever.flatMap(r -> r.retrieve(trimmed))
                .ifPresent(block -> messages.add(new SystemMessage(
                        "（知识库向量检索摘录：本地共用假数据，仅供联调；若与用户问题无关请忽略）\n" + block)));

        String medium = layeredConversationStore.snapshotMediumDigest(sessionId);
        if (!medium.isBlank()) {
            messages.add(new SystemMessage("（本会话中期摘要：更早多轮已折叠为摘录）\n" + medium));
        }

        List<String> facts = longTermFactStore.factsForPrompt(memKey);
        if (!facts.isEmpty()) {
            StringBuilder block = new StringBuilder("（长期记忆：跨会话保存的要点）\n");
            for (String f : facts) {
                block.append("- ").append(f).append('\n');
            }
            messages.add(new SystemMessage(block.toString().strip()));
        }

        openMeteoWeatherService.buildSnippetForModel(trimmed, java.util.Objects.requireNonNullElse(locationHints, ChatLocationHints.EMPTY))
                .ifPresent(s -> messages.add(new SystemMessage("（系统摘录）\n" + s)));

        messages.addAll(layeredConversationStore.snapshotVerbatim(sessionId));
        messages.add(new UserMessage(trimmed));

        ChatResponse response = chatModel.call(new Prompt(messages));
        Generation gen = response.getResult();
        String replyText = "";
        if (gen != null && gen.getOutput() != null) {
            replyText = gen.getOutput().getText();
        }

        layeredConversationStore.appendTurn(sessionId, new UserMessage(trimmed), new AssistantMessage(replyText));
        return replyText;
    }

    private static String memoryUserKey(String userId, String sessionId) {
        if (userId != null && !userId.isBlank()) {
            return userId.strip();
        }
        return sessionId != null ? sessionId.strip() : "";
    }
}
