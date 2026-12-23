package com.mmda.MultiModalApplication.retrieval;

import com.mmda.MultiModalApplication.config.RagProperties;
import com.mmda.MultiModalApplication.exception.DocumentProcessingException;
import com.mmda.MultiModalApplication.vectordb.IndexedDocumentRegistry;
import com.mmda.MultiModalApplication.vectordb.VectorStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RetrieverTest {

    @Mock private VectorStoreService vectorStoreService;
    @Mock private IndexedDocumentRegistry registry;

    private Retriever retriever;

    @BeforeEach
    void setUp() {
        RagProperties props = new RagProperties(150, 3, 0.25, 5, 300);
        retriever = new Retriever(vectorStoreService, registry, props);
    }

    @Test
    void retrieve_returnsEmptyListWithoutCallingVectorStore_whenConversationHasNoDocuments() {
        when(registry.hasDocuments("conv-1")).thenReturn(false);

        List<Document> result = retriever.retrieve("conv-1", "What is the return window?");

        assertThat(result).isEmpty();
        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void retrieve_queriesVectorStoreWithConfiguredTopKAndThreshold_whenDocumentsExist() {
        when(registry.hasDocuments("conv-1")).thenReturn(true);
        List<Document> expected = List.of(new Document("7 days return window"));
        when(vectorStoreService.search("conv-1", "electronics return", 3, 0.25)).thenReturn(expected);

        List<Document> result = retriever.retrieve("conv-1", "electronics return");

        assertThat(result).isEqualTo(expected);
        verify(vectorStoreService).search("conv-1", "electronics return", 3, 0.25);
    }

    @Test
    void retrieve_wrapsRuntimeExceptionInDocumentProcessingException() {
        when(registry.hasDocuments("conv-1")).thenReturn(true);
        when(vectorStoreService.search(anyString(), anyString(), anyInt(), anyDouble()))
                .thenThrow(new RuntimeException("Pinecone connection timeout"));

        assertThatThrownBy(() -> retriever.retrieve("conv-1", "question"))
                .isInstanceOf(DocumentProcessingException.class)
                .hasMessageContaining("Could not search your documents");
    }
}
