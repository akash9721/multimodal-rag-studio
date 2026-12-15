package com.mmda.MultiModalApplication.service;

import com.mmda.MultiModalApplication.dto.DocumentInfo;
import com.mmda.MultiModalApplication.ingestion.IngestionService;
import com.mmda.MultiModalApplication.utils.Helpers;
import com.mmda.MultiModalApplication.vectordb.IndexedDocumentRegistry;
import com.mmda.MultiModalApplication.vectordb.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Document life cycle of a conversation: upload, list, delete. */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final IngestionService ingestionService;
    private final IndexedDocumentRegistry registry;
    private final VectorStoreService vectorStoreService;

    public DocumentService(IngestionService ingestionService, IndexedDocumentRegistry registry,
                           VectorStoreService vectorStoreService) {
        this.ingestionService = ingestionService;
        this.registry = registry;
        this.vectorStoreService = vectorStoreService;
    }

    public DocumentInfo upload(String conversationId, String filename, byte[] bytes) {
        Helpers.requireSafeId(conversationId);
        return ingestionService.ingest(conversationId, filename, bytes);
    }

    public List<DocumentInfo> list(String conversationId) {
        Helpers.requireSafeId(conversationId);
        return registry.snapshot(conversationId).entrySet().stream()
                .map(e -> new DocumentInfo(e.getKey(), e.getValue().size()))
                .toList();
    }

    /** Forgets the conversation's documents and deletes their vectors from Pinecone. */
    public void clear(String conversationId) {
        Helpers.requireSafeId(conversationId);
        Map<String, List<String>> removed = registry.removeAll(conversationId);
        List<String> ids = removed.values().stream().flatMap(List::stream).toList();
        try {
            vectorStoreService.deleteByIds(ids);
        } catch (RuntimeException e) {
            // The chat is already cleared; leftover vectors are harmless because the GUI starts a new conversation id.
            log.warn("Could not delete {} vectors from Pinecone: {}", ids.size(), e.getMessage());
        }
    }
}
