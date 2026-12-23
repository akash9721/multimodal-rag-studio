package com.mmda.MultiModalApplication.service;

import com.mmda.MultiModalApplication.dto.ChatChunk;
import com.mmda.MultiModalApplication.llm.LlmClient;
import com.mmda.MultiModalApplication.retrieval.Retriever;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.core.io.Resource;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock private LlmClient llmClient;
    @Mock private ChatMemory chatMemory;
    @Mock private DocumentService documentService;
    @Mock private Retriever retriever;

    private ChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(llmClient, chatMemory, documentService, retriever);
    }

    @Test
    void chat_rejectsInvalidConversationIdOrBlankMessage() {
        assertThatThrownBy(() -> chatService.chat("bad id!", "hello", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> chatService.chat("conv-1", "   ", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Message must not be empty");
    }

    @Test
    void chat_passesImageDirectlyToLlmWithoutIngestingAsDocument() {
        byte[] pngBytes = new byte[]{1, 2, 3, 4};
        when(retriever.retrieve("conv-1", "Describe this image")).thenReturn(List.of());
        when(llmClient.generate(eq("conv-1"), eq("Describe this image"), any(Resource.class),
                any(MimeType.class), isNull())).thenReturn("A system architecture diagram.");

        String reply = chatService.chat("conv-1", "Describe this image", pngBytes, "image/png", "diagram.png");

        assertThat(reply).isEqualTo("A system architecture diagram.");
        verifyNoInteractions(documentService);
    }

    @Test
    void chat_uploadsSupportedDocumentAndFormatsRetrievedContext() {
        byte[] pdfBytes = "dummy-pdf".getBytes(StandardCharsets.UTF_8);
        Document chunk = new Document("7 days return window",
                Map.of("source_file", "policy.pdf", "chunk_index", 1, "chunk_total", 2));

        when(retriever.retrieve("conv-1", "Return days?")).thenReturn(List.of(chunk));
        when(llmClient.generate(eq("conv-1"), eq("Return days?"), isNull(), isNull(),
                contains("[1] policy.pdf | chunk 1 of 2"))).thenReturn("7 days [1].");

        String reply = chatService.chat("conv-1", "Return days?", pdfBytes, "application/pdf", "policy.pdf");

        assertThat(reply).isEqualTo("7 days [1].");
        verify(documentService).upload("conv-1", "policy.pdf", pdfBytes);
    }

    @Test
    void chatStream_emitsSourcesEventFirstFollowedByTextChunks() {
        Document chunk = new Document("Clothing return window is 15 days.",
                Map.of("source_file", "policy.pdf", "chunk_index", 1, "chunk_total", 3));
        when(retriever.retrieve("conv-1", "Clothing window?")).thenReturn(List.of(chunk));
        when(llmClient.stream(eq("conv-1"), eq("Clothing window?"), isNull(), isNull(), anyString()))
                .thenReturn(Flux.just("You have ", "15 days [1]."));

        List<ChatChunk> events = chatService
                .chatStream("conv-1", "Clothing window?", null, null, null)
                .collectList()
                .block();

        assertThat(events).hasSize(3);
        assertThat(events.get(0).sources()).hasSize(1);
        assertThat(events.get(0).sources().get(0).file()).isEqualTo("policy.pdf");
        assertThat(events.get(1).content()).isEqualTo("You have ");
        assertThat(events.get(2).content()).isEqualTo("15 days [1].");
    }

    @Test
    void clearHistory_clearsBothChatMemoryAndDocumentVectors() {
        chatService.clearHistory("conv-1");

        verify(chatMemory).clear("conv-1");
        verify(documentService).clear("conv-1");
    }
}
