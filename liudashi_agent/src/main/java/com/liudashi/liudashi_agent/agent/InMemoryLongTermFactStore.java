package com.liudashi.liudashi_agent.agent;

import com.liudashi.liudashi_agent.config.ConversationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内长期记忆（默认），重启即丢失。
 */
public final class InMemoryLongTermFactStore implements LongTermFactStore {

    private final ConcurrentHashMap<String, List<String>> byUser = new ConcurrentHashMap<>();
    private final int maxFactsPerUser;

    public InMemoryLongTermFactStore(ConversationProperties conversationProperties) {
        this.maxFactsPerUser = conversationProperties.effectiveLongTermMaxFacts();
    }

    @Override
    public void addFact(String userId, String factLine) {
        if (userId == null || userId.isBlank() || factLine == null || factLine.isBlank()) {
            return;
        }
        String uid = userId.strip();
        String line = factLine.strip();
        byUser.compute(uid, (k, list) -> {
            List<String> n = list != null ? new ArrayList<>(list) : new ArrayList<>();
            n.add(line);
            while (n.size() > maxFactsPerUser) {
                n.remove(0);
            }
            return n;
        });
    }

    @Override
    public List<String> factsForPrompt(String userId) {
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        List<String> list = byUser.get(userId.strip());
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return List.copyOf(list);
    }

    @Override
    public void clearUser(String userId) {
        if (userId != null && !userId.isBlank()) {
            byUser.remove(userId.strip());
        }
    }
}
