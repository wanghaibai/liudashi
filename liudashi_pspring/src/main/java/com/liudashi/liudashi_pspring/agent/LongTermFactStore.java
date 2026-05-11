package com.liudashi.liudashi_pspring.agent;

import java.util.List;

public interface LongTermFactStore {

    void addFact(String memoryKey, String factLine);

    List<String> factsForPrompt(String memoryKey);

    void clearUser(String memoryKey);
}
