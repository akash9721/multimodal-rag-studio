package com.mmda.MultiModalApplication.embeddings;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

/**
 * STEP 3 - EMBEDDINGS (text -> list of numbers that represents its MEANING).
 *
 * In Spring AI the VectorStore already calls the EmbeddingModel by itself inside
 * vectorStore.add(...) and vectorStore.similaritySearch(...), so the normal flow does not need
 * this class. It is kept for debugging (e.g. check the vector length matches your Pinecone index)
 * and for custom similarity logic later.
 *
 * The EmbeddingModel bean is created from spring.ai.openai.embedding.* in application.yaml.
 */
@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    /** @return the embedding; its length equals spring.ai.openai.embedding.dimensions */
    public float[] embed(String text) {
        return embeddingModel.embed(text);
    }
}
