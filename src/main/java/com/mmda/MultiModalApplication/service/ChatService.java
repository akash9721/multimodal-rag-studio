package com.mmda.MultiModalApplication.service;

import com.mmda.MultiModalApplication.dto.ChatChunk;
import com.mmda.MultiModalApplication.dto.DocumentInfo;
import com.mmda.MultiModalApplication.dto.SourceInfo;
import com.mmda.MultiModalApplication.ingestion.DocumentLoader;
import com.mmda.MultiModalApplication.llm.LlmClient;
import com.mmda.MultiModalApplication.retrieval.Retriever;
import com.mmda.MultiModalApplication.utils.Helpers;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * THE MAIN FLOW - runs for every question.
 *
 *   upload is an IMAGE     -> sent to the model as a picture (vision)
 *   upload is a DOCUMENT   -> ingested into the vector DB (DocumentService -> IngestionService)
 *   conversation has docs  -> Retriever finds the best chunks -> added to the system prompt (RAG)
 *   otherwise              -> a normal chat question
 */
@Service
public class ChatService {

    private static final Set<String> IMAGE_TYPES =
            Set.of("image/png", "image/jpeg", "image/webp", "image/gif");

    private final LlmClient llmClient;
    private final ChatMemory chatMemory;
    private final DocumentService documentService;
    private final Retriever retriever;

    public ChatService(LlmClient llmClient, ChatMemory chatMemory, DocumentService documentService,
                       Retriever retriever) {
        this.llmClient = llmClient;
        this.chatMemory = chatMemory;
        this.documentService = documentService;
        this.retriever = retriever;
    }

    /** Everything the model needs for one turn (sources = the passages shown under the answer). */
    private record Prepared(String text, Resource image, MimeType mimeType, String documentContext,
                            List<SourceInfo> sources) {
    }

    public String chat(String conversationId, String message, byte[] file, String contentType, String filename) {
        Prepared p = prepare(conversationId, message, file, contentType, filename);
        return llmClient.generate(conversationId, p.text(), p.image(), p.mimeType(), p.documentContext());
    }

    /**
     * Streaming answer. When documents were searched, the FIRST event carries the sources,
     * then the answer text follows piece by piece.
     */
    public Flux<ChatChunk> chatStream(String conversationId, String message, byte[] file, String contentType,
                                      String filename) {
        Prepared p = prepare(conversationId, message, file, contentType, filename);
        Flux<ChatChunk> tokens = llmClient
                .stream(conversationId, p.text(), p.image(), p.mimeType(), p.documentContext())
                .map(ChatChunk::text);
        return p.sources().isEmpty()
                ? tokens
                : Flux.concat(Flux.just(ChatChunk.ofSources(p.sources())), tokens);
    }

    public List<DocumentInfo> listDocuments(String conversationId) {
        return documentService.list(conversationId);
    }

    /** Forgets the chat history AND the uploaded documents (vectors) of this conversation. */
    public void clearHistory(String conversationId) {
        Helpers.requireSafeId(conversationId);
        chatMemory.clear(conversationId);
        documentService.clear(conversationId);
    }

    private Prepared prepare(String conversationId, String message, byte[] file, String contentType, String filename) {
        Helpers.requireSafeId(conversationId);
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message must not be empty");
        }

        Resource image = null;
        MimeType mimeType = null;

        if (file != null && file.length > 0) {
            String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
            if (IMAGE_TYPES.contains(type)) {
                image = new ByteArrayResource(file);
                mimeType = MimeTypeUtils.parseMimeType(type);
            } else if (DocumentLoader.isSupported(filename)) {
                documentService.upload(conversationId, filename, file);   // read -> chunk -> embed -> Pinecone
            } else {
                throw new IllegalArgumentException("Unsupported file. Upload an image (PNG, JPEG, WebP, GIF) "
                        + "or a document (PDF, DOCX, TXT, MD, CSV, PPTX, XLSX).");
            }
        }

        // RETRIEVE: embedding search in Pinecone (empty when the conversation has no documents)
        List<Document> chunks = retriever.retrieve(conversationId, message);
        String documentContext = chunks.isEmpty() ? null : Helpers.formatContext(chunks);

        return new Prepared(message, image, mimeType, documentContext, Helpers.toSources(chunks));
    }
}
