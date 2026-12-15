package com.mmda.MultiModalApplication.ingestion;

import com.mmda.MultiModalApplication.chunking.DocumentChunker;
import com.mmda.MultiModalApplication.config.RagProperties;
import com.mmda.MultiModalApplication.dto.DocumentInfo;
import com.mmda.MultiModalApplication.exception.DocumentProcessingException;
import com.mmda.MultiModalApplication.utils.Helpers;
import com.mmda.MultiModalApplication.vectordb.IndexedDocumentRegistry;
import com.mmda.MultiModalApplication.vectordb.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * INGESTION PIPELINE - runs when a user uploads a document (not at startup).
 *
 *   file -> Documents -> chunks -> (embedding happens inside the VectorStore) -> Pinecone
 *
 * Python-style layout: DocumentLoader (read) -> DocumentChunker (split) -> VectorStoreService (store).
 * This class only coordinates them.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final DocumentLoader loader;
    private final DocumentChunker chunker;
    private final VectorStoreService vectorStoreService;
    private final IndexedDocumentRegistry registry;
    private final RagProperties props;

    public IngestionService(DocumentLoader loader, DocumentChunker chunker, VectorStoreService vectorStoreService,
                            IndexedDocumentRegistry registry, RagProperties props) {
        this.loader = loader;
        this.chunker = chunker;
        this.vectorStoreService = vectorStoreService;
        this.registry = registry;
        this.props = props;
    }

    public DocumentInfo ingest(String conversationId, String filename, byte[] bytes) {
        String name = Helpers.sanitizeFilename(filename);

        // limit: a conversation can hold only a few documents (re-uploading the same name is allowed)
        if (!registry.contains(conversationId, name) && registry.count(conversationId) >= props.maxDocsPerConversation()) {
            throw new IllegalArgumentException("Document limit reached (" + props.maxDocsPerConversation()
                    + "). Click \"Clear chat\" to start fresh.");
        }

        // 1. READ: file -> Documents
        List<Document> pages = loader.load(name, bytes);

        // 2. SPLIT: Documents -> small chunks
        List<Document> chunks = chunker.chunk(pages);
        if (chunks.isEmpty()) {
            throw new IllegalArgumentException("No readable text found in \"" + name + "\".");
        }
        if (chunks.size() > props.maxChunksPerFile()) {
            throw new IllegalArgumentException("\"" + name + "\" is too large (" + chunks.size()
                    + " chunks, maximum " + props.maxChunksPerFile() + "). Upload a smaller file.");
        }

        // 3. PREPARE: stable id + metadata on every chunk
        List<Document> prepared = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Document chunk = chunks.get(i);
            Map<String, Object> metadata = new HashMap<>(chunk.getMetadata());   // copy: the original may be immutable
            metadata.put("conversation_id", conversationId);   // the search filter uses this key: do not rename
            metadata.put("source_file", name);
            metadata.put("chunk_index", i + 1);
            metadata.put("chunk_total", chunks.size());

            String id = Helpers.deterministicId(conversationId, name, i, chunk.getText());
            prepared.add(new Document(id, chunk.getText(), metadata));
            ids.add(id);
        }

        // 4. STORE: remove the old version of this file (if any), embed the chunks and upsert into Pinecone
        try {
            vectorStoreService.deleteByIds(registry.idsOf(conversationId, name));
            vectorStoreService.save(prepared);
            boolean ready = vectorStoreService.waitUntilSearchable(
                    conversationId, prepared.get(0).getText(), prepared.get(0).getId(), 15_000);
            if (!ready) {
                log.warn("Chunks of {} are not searchable yet; the first answer may miss them", name);
            }
        } catch (RuntimeException e) {
            throw new DocumentProcessingException(
                    "Could not index \"" + name + "\". Please check the embedding model and Pinecone settings.", e);
        }
        registry.register(conversationId, name, ids);
        log.info("Indexed {} | conversation {} | chunks stored: {}", name, conversationId, ids.size());
        return new DocumentInfo(name, ids.size());
    }
}
