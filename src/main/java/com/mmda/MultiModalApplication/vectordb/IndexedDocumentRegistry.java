package com.mmda.MultiModalApplication.vectordb;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remembers WHICH documents (and which chunk ids) each conversation has put into Pinecone.
 * A vector database can search but cannot easily "list files", so this small in-memory
 * registry powers the GUI's document bar and lets us delete a conversation's vectors later.
 *
 * It is lost on restart (the vectors stay in Pinecone, but the chat starts without documents).
 */
@Component
public class IndexedDocumentRegistry {

    /** conversationId -> (file name -> chunk ids), in upload order */
    private final Map<String, Map<String, List<String>>> data = new ConcurrentHashMap<>();

    public void register(String conversationId, String filename, List<String> chunkIds) {
        data.computeIfAbsent(conversationId, k -> Collections.synchronizedMap(new LinkedHashMap<>()))
                .put(filename, List.copyOf(chunkIds));
    }

    public boolean hasDocuments(String conversationId) {
        Map<String, List<String>> docs = data.get(conversationId);
        return docs != null && !docs.isEmpty();
    }

    public boolean contains(String conversationId, String filename) {
        Map<String, List<String>> docs = data.get(conversationId);
        return docs != null && docs.containsKey(filename);
    }

    public int count(String conversationId) {
        Map<String, List<String>> docs = data.get(conversationId);
        return docs == null ? 0 : docs.size();
    }

    public List<String> idsOf(String conversationId, String filename) {
        Map<String, List<String>> docs = data.get(conversationId);
        return docs == null ? List.of() : docs.getOrDefault(filename, List.of());
    }

    /** A copy of this conversation's documents (name -> chunk ids). */
    public Map<String, List<String>> snapshot(String conversationId) {
        Map<String, List<String>> docs = data.get(conversationId);
        if (docs == null) {
            return Map.of();
        }
        synchronized (docs) {
            return new LinkedHashMap<>(docs);
        }
    }

    /** Forgets the conversation and returns what it held (so the caller can delete the vectors). */
    public Map<String, List<String>> removeAll(String conversationId) {
        Map<String, List<String>> removed = data.remove(conversationId);
        if (removed == null) {
            return Map.of();
        }
        synchronized (removed) {
            return new LinkedHashMap<>(removed);
        }
    }
}
