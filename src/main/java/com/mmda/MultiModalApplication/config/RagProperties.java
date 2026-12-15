package com.mmda.MultiModalApplication.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Typed holder for the "rag:" block of application.yaml
 * (same idea as RagProperties in your rag-ecommerce-support project).
 *
 * @param chunkSize              maximum TOKENS in one chunk
 * @param topK                   how many most-similar chunks are sent to the LLM per question
 * @param similarityThreshold    0.0 = accept every result; raise it (e.g. 0.3) to drop weak matches
 * @param maxDocsPerConversation how many documents one conversation may upload
 * @param maxChunksPerFile       safety limit: bigger files are rejected (each chunk costs one embedding)
 */
@ConfigurationProperties(prefix = "rag")
public record RagProperties(
        @DefaultValue("400") int chunkSize,
        @DefaultValue("5") int topK,
        @DefaultValue("0.0") double similarityThreshold,
        @DefaultValue("5") int maxDocsPerConversation,
        @DefaultValue("300") int maxChunksPerFile
) {
}
