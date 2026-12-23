package com.mmda.MultiModalApplication.chunking;

import com.mmda.MultiModalApplication.config.RagProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentChunkerTest {

    @Test
    void chunk_splitsLargeDocumentIntoSmallerChunks_andPreservesParentMetadata() {
        RagProperties smallChunkProps = new RagProperties(50, 3, 0.0, 5, 300);
        DocumentChunker chunker = new DocumentChunker(smallChunkProps);

        String longText = "ShopNest electronics return policy allows returns within 7 days of delivery. ".repeat(30);
        Document parent = new Document(longText, Map.of("page_number", 1, "department", "support"));

        List<Document> chunks = chunker.chunk(List.of(parent));

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.getText()).isNotBlank();
            assertThat(chunk.getMetadata()).containsEntry("page_number", 1);
            assertThat(chunk.getMetadata()).containsEntry("department", "support");
        });
    }

    @Test
    void chunk_keepsShortTextInSingleChunk() {
        RagProperties defaultProps = new RagProperties(400, 5, 0.0, 5, 300);
        DocumentChunker chunker = new DocumentChunker(defaultProps);

        List<Document> chunks = chunker.chunk(List.of(new Document("Short return policy note.")));

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).getText()).contains("Short return policy note.");
    }
}
