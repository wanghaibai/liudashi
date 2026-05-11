package com.liudashi.liudashi_agent.agent;

import com.liudashi.liudashi_agent.config.ConversationProperties;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 短期：最近若干轮用户/助手原文；超出部分折叠进中期文本摘要（仍在本会话内）。
 */
@Component
public class LayeredConversationStore {

    private static final class SessionState {
        private final List<ChatMessage> verbatim = new ArrayList<>();
        private final StringBuilder mediumDigest = new StringBuilder();

        private synchronized void appendAndMaybeFold(
                UserMessage userMessage,
                AiMessage aiMessage,
                int shortTermPairs,
                int mediumDigestMaxChars) {
            verbatim.add(userMessage);
            verbatim.add(aiMessage);
            while (verbatim.size() > shortTermPairs * 2) {
                foldOldestIntoDigest(mediumDigest, verbatim, mediumDigestMaxChars);
            }
        }

        private static void foldOldestIntoDigest(StringBuilder digest, List<ChatMessage> verbatim, int maxChars) {
            if (verbatim.size() < 2) {
                return;
            }
            ChatMessage u = verbatim.remove(0);
            ChatMessage a = verbatim.remove(0);
            String line = "【早前】问：" + clip(textOf(u), 300) + " 答：" + clip(textOf(a), 300) + "\n";
            digest.append(line);
            while (digest.length() > maxChars) {
                int nl = digest.indexOf("\n");
                if (nl < 0) {
                    digest.delete(0, Math.min(500, digest.length()));
                } else {
                    digest.delete(0, nl + 1);
                }
            }
        }

        private static String clip(String s, int max) {
            if (s == null) {
                return "";
            }
            String t = s.strip();
            return t.length() <= max ? t : t.substring(0, max) + "…";
        }

        private static String textOf(ChatMessage m) {
            if (m instanceof UserMessage um) {
                return um.singleText();
            }
            if (m instanceof AiMessage am) {
                return am.text();
            }
            return "";
        }

        private synchronized List<ChatMessage> verbatimSnapshot() {
            return List.copyOf(verbatim);
        }

        private synchronized String digestSnapshot() {
            return mediumDigest.toString().strip();
        }

        private synchronized void clear() {
            verbatim.clear();
            mediumDigest.setLength(0);
        }
    }

    private final ConcurrentHashMap<String, SessionState> sessions = new ConcurrentHashMap<>();
    private final int shortTermPairs;
    private final int mediumDigestMaxChars;

    public LayeredConversationStore(ConversationProperties conversationProperties) {
        this.shortTermPairs = conversationProperties.effectiveShortTermPairs();
        this.mediumDigestMaxChars = conversationProperties.effectiveMediumDigestMaxChars();
    }

    /** 近期原文轮次（不含本轮尚未写入的用户句） */
    public List<ChatMessage> snapshotVerbatim(String sessionId) {
        SessionState st = sessions.get(sessionId);
        if (st == null) {
            return List.of();
        }
        return st.verbatimSnapshot();
    }

    /** 本会话「中期」摘录：由更早轮次折叠而来，可能为空 */
    public String snapshotMediumDigest(String sessionId) {
        SessionState st = sessions.get(sessionId);
        if (st == null) {
            return "";
        }
        return st.digestSnapshot();
    }

    public void appendTurn(String sessionId, UserMessage userMessage, AiMessage aiMessage) {
        SessionState st = sessions.computeIfAbsent(sessionId, k -> new SessionState());
        st.appendAndMaybeFold(userMessage, aiMessage, shortTermPairs, mediumDigestMaxChars);
    }

    public void clear(String sessionId) {
        SessionState st = sessions.get(sessionId);
        if (st != null) {
            st.clear();
        }
        sessions.remove(sessionId);
    }
}
