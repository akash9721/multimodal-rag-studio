package com.mmda.MultiModalApplication.api;

import com.mmda.MultiModalApplication.dto.DocumentInfo;
import com.mmda.MultiModalApplication.service.DocumentService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * API LAYER - documents of one conversation.
 *   GET  /api/chat/{conversationId}/documents  -> list (the GUI shows them as chips)
 *   POST /api/chat/{conversationId}/documents  -> upload ONLY (no question), handy for Postman tests
 */
@RestController
@RequestMapping("/api/chat/{conversationId}/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    public List<DocumentInfo> list(@PathVariable String conversationId) {
        return documentService.list(conversationId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentInfo upload(@PathVariable String conversationId,
                               @RequestParam MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("The file is empty");
        }
        return documentService.upload(conversationId, file.getOriginalFilename(), file.getBytes());
    }
}
