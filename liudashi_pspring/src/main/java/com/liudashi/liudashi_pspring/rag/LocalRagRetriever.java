package com.liudashi.liudashi_pspring.rag;

import com.liudashi.liudashi_pspring.config.RagProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Optional;

public final class LocalRagRetriever {

    private final VectorStore vectorStore;
    private final RagProperties ragProperties;

    public LocalRagRetriever(VectorStore vectorStore, RagProperties ragProperties) {
        this.vectorStore = vectorStore;
        this.ragProperties = ragProperties;
    }

    public Optional<String> retrieve(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return Optional.empty();
        }
        SearchRequest req = SearchRequest.builder()
                .query(userMessage.strip())
                .topK(ragProperties.effectiveMaxResults())
                .similarityThreshold(ragProperties.effectiveMinScore())
                .build();
        List<Document> matches = vectorStore.similaritySearch(req);
        if (matches == null || matches.isEmpty()) {
            return Optional.empty();
        }
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (Document d : matches) {
            Double score = d.getScore();
            String line = d.getText() != null ? d.getText() : "";
            sb.append(i++).append(". ");
            if (score != null) {
                sb.append("[相似度 ").append(String.format("%.3f", score)).append("] ");
            }
            sb.append(line.strip()).append('\n');
        }
        return Optional.of(sb.toString().strip());
    }
}
