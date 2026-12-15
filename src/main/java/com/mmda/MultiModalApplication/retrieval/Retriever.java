package com.mmda.MultiModalApplication.retrieval;

import com.mmda.MultiModalApplication.config.RagProperties;
import com.mmda.MultiModalApplication.exception.DocumentProcessingException;
import com.mmda.MultiModalApplication.vectordb.IndexedDocumentRegistry;
import com.mmda.MultiModalApplication.vectordb.VectorStoreService;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * STEP 5 - RETRIEVAL (the "R" in RAG).
 * Given the user's question, return the most relevant chunks of THIS conversation's documents.
 *
 * Later you can add here: metadata filters, re-ranking, hybrid (keyword + vector) search,
 * query rewriting ... without touching the vector DB layer or the service layer.
 */
@Component
public class Retriever {

    private final VectorStoreService vectorStoreService;
    private final IndexedDocumentRegistry registry;
    private final RagProperties props;

    public Retriever(VectorStoreService vectorStoreService, IndexedDocumentRegistry registry, RagProperties props) {
        this.vectorStoreService = vectorStoreService;
        this.registry = registry;
        this.props = props;
    }

    /** @return up to rag.top-k chunks; an EMPTY list when this conversation has no documents */
    public List<Document> retrieve(String conversationId, String question) {
        if (!registry.hasDocuments(conversationId)) {
            return List.of();   // plain chat: no need to call the embedding model or Pinecone
        }
        try {
            return vectorStoreService.search(conversationId, question, props.topK(), props.similarityThreshold());
        } catch (RuntimeException e) {
            throw new DocumentProcessingException(
                    "Could not search your documents. Please check the embedding model and Pinecone settings.", e);
        }
    }
}
