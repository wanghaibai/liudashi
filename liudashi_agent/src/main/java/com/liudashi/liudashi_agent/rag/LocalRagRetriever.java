package com.liudashi.liudashi_agent.rag;

import com.liudashi.liudashi_agent.config.RagProperties;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;

import java.util.List;
import java.util.Optional;

/**
 * 本地内存向量库检索（共用库，无按用户隔离）。依赖 {@link LocalRagConfiguration} 注册 Bean。
 */
public final class LocalRagRetriever {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final RagProperties ragProperties;

    public LocalRagRetriever(
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore,
            RagProperties ragProperties) {
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.ragProperties = ragProperties;
    }

    public Optional<String> retrieve(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return Optional.empty();
        }
        Embedding query = embeddingModel.embed(userMessage.strip()).content();
        EmbeddingSearchRequest req = EmbeddingSearchRequest.builder()
                .queryEmbedding(query)
                .maxResults(ragProperties.effectiveMaxResults())
                .minScore(ragProperties.effectiveMinScore())
                .build();
        EmbeddingSearchResult<TextSegment> result = embeddingStore.search(req);
        List<EmbeddingMatch<TextSegment>> matches = result.matches();
        if (matches == null || matches.isEmpty()) {
            return Optional.empty();
        }
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (EmbeddingMatch<TextSegment> m : matches) {
            Double score = m.score();
            String line = m.embedded() != null ? m.embedded().text() : "";
            sb.append(i++).append(". ");
            if (score != null) {
                sb.append("[相似度 ").append(String.format("%.3f", score)).append("] ");
            }
            sb.append(line.strip()).append('\n');
        }
        return Optional.of(sb.toString().strip());
    }
}
