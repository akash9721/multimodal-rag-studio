package com.mmda.MultiModalApplication.api;

import com.mmda.MultiModalApplication.dto.ChatChunk;
import com.mmda.MultiModalApplication.dto.ChatResponse;
import com.mmda.MultiModalApplication.exception.DocumentProcessingException;
import com.mmda.MultiModalApplication.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;

/**
 * API LAYER - handles HTTP only, no business logic.
 * The upload (image OR document) is sent as the form field "file"; "image" still works for old clients.
 */
@RestController
@RequestMapping("/api")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /** Normal request: waits and returns the complete answer as JSON. */
    @PostMapping("/chat")
    public ChatResponse chat(@RequestParam String message,
                             @RequestParam(defaultValue = "default") String conversationId,
                             @RequestParam(required = false) MultipartFile file,
                             @RequestParam(required = false) MultipartFile image) throws IOException {
        MultipartFile upload = pick(file, image);
        String reply = chatService.chat(conversationId, message, bytesOf(upload), typeOf(upload), nameOf(upload));
        return new ChatResponse(conversationId, reply);
    }

    /**
     * Streaming request: sends the answer piece by piece as Server-Sent Events.
     * produces = TEXT_EVENT_STREAM is REQUIRED, otherwise Spring waits for the whole answer.
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ChatChunk> chatStream(@RequestParam String message,
                                      @RequestParam(defaultValue = "default") String conversationId,
                                      @RequestParam(required = false) MultipartFile file,
                                      @RequestParam(required = false) MultipartFile image) throws IOException {
        // read the upload now, before the request goes async
        MultipartFile upload = pick(file, image);
        final byte[] bytes = bytesOf(upload);
        final String type = typeOf(upload);
        final String name = nameOf(upload);

        return Flux.defer(() -> chatService.chatStream(conversationId, message, bytes, type, name))
                .map(ChatChunk::text)
                .onErrorResume(ex -> {
                    if (ex instanceof IllegalArgumentException) {
                        return Flux.just(ChatChunk.error(ex.getMessage()));
                    }
                    if (ex instanceof DocumentProcessingException) {
                        log.error("Document processing failed", ex);
                        return Flux.just(ChatChunk.error(ex.getMessage()));
                    }
                    log.error("Streaming failed", ex);
                    return Flux.just(ChatChunk.error("The AI service failed to respond. Please try again."));
                });
    }

    /** Clears chat memory AND the uploaded documents (vectors) of this conversation. */
    @DeleteMapping("/chat/{conversationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearChat(@PathVariable String conversationId) {
        chatService.clearHistory(conversationId);
    }

    // ---- small helpers ----
    private static MultipartFile pick(MultipartFile file, MultipartFile image) {
        return (file != null && !file.isEmpty()) ? file : image;
    }

    private static byte[] bytesOf(MultipartFile f) throws IOException {
        return (f != null && !f.isEmpty()) ? f.getBytes() : null;
    }

    private static String typeOf(MultipartFile f) {
        return f != null ? f.getContentType() : null;
    }

    private static String nameOf(MultipartFile f) {
        return f != null ? f.getOriginalFilename() : null;
    }
}
