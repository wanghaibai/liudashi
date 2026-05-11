package com.liudashi.liudashi_pspring.agent;

import com.liudashi.liudashi_pspring.config.ConversationProperties;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LayeredConversationStore {

    private static final class SessionState {
        private final List<Message> verbatim = new ArrayList<>();
        private final StringBuilder mediumDigest = new StringBuilder();

        private synchronized void appendAndMaybeFold(
                UserMessage userMessage,
                AssistantMessage aiMessage,
                int shortTermPairs,
                int mediumDigestMaxChars) {
            verbatim.add(userMessage);
            verbatim.add(aiMessage);
            while (verbatim.size() > shortTermPairs * 2) {
                foldOldestIntoDigest(mediumDigest, verbatim, mediumDigestMaxChars);
            }
        }

        private static void foldOldestIntoDigest(StringBuilder digest, List<Message> verbatim, int maxChars) {
            if (verbatim.size() < 2) {
                return;
            }
            Message u = verbatim.remove(0);
            Message a = verbatim.remove(0);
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

        private static String textOf(Message m) {
            return m.getText();
        }

        private synchronized List<Message> verbatimSnapshot() {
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

    public List<Message> snapshotVerbatim(String sessionId) {
        SessionState st = sessions.get(sessionId);
        if (st == null) {
            return List.of();
        }
        return st.verbatimSnapshot();
    }

    public String snapshotMediumDigest(String sessionId) {
        SessionState st = sessions.get(sessionId);
        if (st == null) {
            return "";
        }
        return st.digestSnapshot();
    }

    public void appendTurn(String sessionId, UserMessage userMessage, AssistantMessage aiMessage) {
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
