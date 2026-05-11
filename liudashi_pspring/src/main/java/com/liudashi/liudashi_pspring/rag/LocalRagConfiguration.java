package com.liudashi.liudashi_pspring.rag;

import com.liudashi.liudashi_pspring.config.RagProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformers.TransformersEmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@ConditionalOnProperty(prefix = "liudashi.rag", name = "enabled", havingValue = "true")
public class LocalRagConfiguration {

    private static final Logger log = LoggerFactory.getLogger(LocalRagConfiguration.class);

    @Bean(name = "ragEmbeddingModel")
    TransformersEmbeddingModel ragEmbeddingModel() {
        log.info("初始化 Spring AI TransformersEmbeddingModel（all-MiniLM-L6-v2 ONNX，首次可能下载资源）…");
        return new TransformersEmbeddingModel();
    }

    @Bean
    SimpleVectorStore ragVectorStore(EmbeddingModel ragEmbeddingModel) {
        return SimpleVectorStore.builder(ragEmbeddingModel).build();
    }

    @Bean
    LocalRagRetriever localRagRetriever(VectorStore ragVectorStore, RagProperties ragProperties) {
        return new LocalRagRetriever(ragVectorStore, ragProperties);
    }

    @Bean
    ApplicationRunner ragFakeCorpusSeed(SimpleVectorStore ragVectorStore) {
        return args -> {
            try {
                int n = 0;
                for (String line : FakeRagCorpus.LINES) {
                    ragVectorStore.add(List.of(new Document(line)));
                    n++;
                }
                log.info("RAG 假知识库已向量化写入 {} 条（共用库，Spring AI SimpleVectorStore）", n);
            } catch (Exception e) {
                log.error("RAG 假数据向量化失败（可检查网络以下载 ONNX，或暂时设置 liudashi.rag.enabled=false）", e);
            }
        };
    }
}
