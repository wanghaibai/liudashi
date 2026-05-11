package com.liudashi.liudashi_agent.rag;

import com.liudashi.liudashi_agent.config.RagProperties;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 本地 Windows 联调：CPU 小模型 + 内存向量库，无需单独安装 Qdrant/Milvus。
 * 首次启动会从网络拉取 ONNX 权重（需联网）；测试请关闭 {@code liudashi.rag.enabled}。
 */
@Configuration
@ConditionalOnProperty(prefix = "liudashi.rag", name = "enabled", havingValue = "true")
public class LocalRagConfiguration {

    private static final Logger log = LoggerFactory.getLogger(LocalRagConfiguration.class);

    @Bean
    EmbeddingModel ragEmbeddingModel() {
        log.info("初始化本地向量模型 AllMiniLmL6V2（首次可能下载权重，请稍候）…");
        return new AllMiniLmL6V2EmbeddingModel();
    }

    @Bean
    EmbeddingStore<TextSegment> ragEmbeddingStore() {
        return new InMemoryEmbeddingStore<>();
    }

    @Bean
    LocalRagRetriever localRagRetriever(
            EmbeddingModel ragEmbeddingModel,
            EmbeddingStore<TextSegment> ragEmbeddingStore,
            RagProperties ragProperties) {
        return new LocalRagRetriever(ragEmbeddingModel, ragEmbeddingStore, ragProperties);
    }

    @Bean
    ApplicationRunner ragFakeCorpusSeed(EmbeddingModel ragEmbeddingModel, EmbeddingStore<TextSegment> ragEmbeddingStore) {
        return args -> {
            try {
                int n = 0;
                for (String line : FakeRagCorpus.LINES) {
                    TextSegment seg = TextSegment.from(line);
                    Embedding emb = ragEmbeddingModel.embed(seg).content();
                    ragEmbeddingStore.add(emb, seg);
                    n++;
                }
                log.info("RAG 假知识库已向量化写入 {} 条（共用库）", n);
            } catch (Exception e) {
                log.error("RAG 假数据向量化失败（可检查网络以下载 ONNX 权重，或暂时设置 liudashi.rag.enabled=false）", e);
            }
        };
    }
}
