package com.mmda.MultiModalApplication.vectordb;

import com.mmda.MultiModalApplication.utils.Helpers;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * STEP 4 - VECTOR DATABASE (Pinecone).
 * The ONLY class that knows the VectorStore interface. To move to PGVector / Chroma / Redis
 * you change the dependency + YAML and (at most) this class.
 *
 * add() and similaritySearch() call the EmbeddingModel automatically (text -> vector).
 * Every chunk carries the metadata "conversation_id", so each chat only searches ITS OWN documents.
 */
@Service
public class VectorStoreService {

    private final VectorStore vectorStore;

    public VectorStoreService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /** Embeds the chunks and upserts vectors + text + metadata into Pinecone. */
    public void save(List<Document> chunks) {
        if (!chunks.isEmpty()) {
            vectorStore.add(chunks);
        }
    }

    /**
     * Semantic search limited to ONE conversation.
     *
     * @return up to topK chunks whose vectors are closest in meaning to the query
     */
    public List<Document> search(String conversationId, String query, int topK, double similarityThreshold) {
        Helpers.requireSafeId(conversationId);   // the id is used inside the filter text
        return vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(query)
                        .topK(topK)
                        .similarityThreshold(similarityThreshold)
                        .filterExpression("conversation_id == '" + conversationId + "'")
                        .build());
    }

    /** Removes chunks by id (used when a document is re-uploaded or the chat is cleared). */
    public void deleteByIds(List<String> ids) {
        if (!ids.isEmpty()) {
            vectorStore.delete(ids);
        }
    }

    /**
     * Pinecone (serverless) makes new vectors searchable after a short delay. Without waiting,
     * a question asked right after an upload could miss the new document.
     * We search with the chunk's own text until that chunk comes back (or the timeout passes).
     *
     * @return true when the chunk became searchable in time
     */
    public boolean waitUntilSearchable(String conversationId, String probeText, String expectedId, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            List<Document> hits = search(conversationId, probeText, 5, 0.0);
            if (hits.stream().anyMatch(d -> expectedId.equals(d.getId()))) {
                return true;
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }
}
