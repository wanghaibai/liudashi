package com.liudashi.liudashi_agent.agent;

import java.util.List;

/**
 * 长期记忆：按 userId 存若干条事实。实现可为内存或 Redis（见 {@link com.liudashi.liudashi_agent.config.LongTermStorageConfiguration}）。
 */
public interface LongTermFactStore {

    void addFact(String userId, String factLine);

    List<String> factsForPrompt(String userId);

    void clearUser(String userId);
}
