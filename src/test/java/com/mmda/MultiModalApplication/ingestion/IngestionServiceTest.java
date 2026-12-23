package com.mmda.MultiModalApplication.ingestion;

import com.mmda.MultiModalApplication.chunking.DocumentChunker;
import com.mmda.MultiModalApplication.config.RagProperties;
import com.mmda.MultiModalApplication.dto.DocumentInfo;
import com.mmda.MultiModalApplication.exception.DocumentProcessingException;
import com.mmda.MultiModalApplication.vectordb.IndexedDocumentRegistry;
import com.mmda.MultiModalApplication.vectordb.VectorStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IngestionServiceTest {

    @Mock private DocumentLoader loader;
    @Mock private DocumentChunker chunker;
    @Mock private VectorStoreService vectorStoreService;
    @Mock private IndexedDocumentRegistry registry;

    private IngestionService ingestionService;

    @BeforeEach
    void setUp() {
        RagProperties props = new RagProperties(400, 5, 0.0, 2, 3); // maxDocs=2, maxChunks=3 for easy boundary testing
        ingestionService = new IngestionService(loader, chunker, vectorStoreService, registry, props);
    }

    @Test
    void ingest_attachesMetadataSavesToVectorStoreAndRegistersIds() {
        byte[] bytes = "sample pdf".getBytes(StandardCharsets.UTF_8);
        when(registry.contains("conv-1", "return-policy.pdf")).thenReturn(false);
        when(registry.count("conv-1")).thenReturn(0);
        when(loader.load("return-policy.pdf", bytes)).thenReturn(List.of(new Document("Full text")));
        when(chunker.chunk(anyList())).thenReturn(List.of(
                new Document("Chunk one text"),
                new Document("Chunk two text")
        ));
        when(registry.idsOf("conv-1", "return-policy.pdf")).thenReturn(List.of("old-id-1"));
        when(vectorStoreService.waitUntilSearchable(eq("conv-1"), eq("Chunk one text"), anyString(), eq(15_000L)))
                .thenReturn(true);

        DocumentInfo info = ingestionService.ingest("conv-1", "../uploads/return-policy.pdf", bytes);

        assertThat(info).isEqualTo(new DocumentInfo("return-policy.pdf", 2));
        verify(vectorStoreService).deleteByIds(List.of("old-id-1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Document>> docsCaptor = ArgumentCaptor.forClass(List.class);
        verify(vectorStoreService).save(docsCaptor.capture());

        List<Document> saved = docsCaptor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getMetadata())
                .containsEntry("conversation_id", "conv-1")
                .containsEntry("source_file", "return-policy.pdf")
                .containsEntry("chunk_index", 1)
                .containsEntry("chunk_total", 2);
        assertThat(saved.get(1).getMetadata()).containsEntry("chunk_index", 2);

        verify(registry).register(eq("conv-1"), eq("return-policy.pdf"), argThat(ids -> ids.size() == 2));
    }

    @Test
    void ingest_rejectsNewDocumentWhenConversationLimitReached() {
        when(registry.contains("conv-1", "third.pdf")).thenReturn(false);
        when(registry.count("conv-1")).thenReturn(2); // equals maxDocsPerConversation = 2

        assertThatThrownBy(() -> ingestionService.ingest("conv-1", "third.pdf", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Document limit reached (2)");

        verifyNoInteractions(loader, chunker, vectorStoreService);
    }

    @Test
    void ingest_rejectsFileWithNoReadableTextOrExceedingMaxChunks() {
        byte[] bytes = new byte[]{1};
        when(registry.contains(anyString(), anyString())).thenReturn(false);
        when(registry.count(anyString())).thenReturn(0);
        when(loader.load(eq("empty.pdf"), eq(bytes))).thenReturn(List.of(new Document("")));
        when(chunker.chunk(anyList())).thenReturn(List.of());

        assertThatThrownBy(() -> ingestionService.ingest("conv-1", "empty.pdf", bytes))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No readable text found");

        when(chunker.chunk(anyList())).thenReturn(List.of(
                new Document("1"), new Document("2"), new Document("3"), new Document("4") // 4 > maxChunks(3)
        ));

        assertThatThrownBy(() -> ingestionService.ingest("conv-1", "empty.pdf", bytes))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("too large (4 chunks, maximum 3)");
    }

    @Test
    void ingest_wrapsVectorStoreFailuresInDocumentProcessingException() {
        byte[] bytes = new byte[]{1};
        when(registry.contains(anyString(), anyString())).thenReturn(false);
        when(registry.count(anyString())).thenReturn(0);
        when(loader.load(anyString(), any())).thenReturn(List.of(new Document("text")));
        when(chunker.chunk(anyList())).thenReturn(List.of(new Document("chunk")));
        doThrow(new RuntimeException("Pinecone 503")).when(vectorStoreService).save(anyList());

        assertThatThrownBy(() -> ingestionService.ingest("conv-1", "doc.pdf", bytes))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("Could not index \"doc.pdf\"");
    }
}
