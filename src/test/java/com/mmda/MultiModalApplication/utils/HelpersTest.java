package com.mmda.MultiModalApplication.utils;

import com.mmda.MultiModalApplication.dto.SourceInfo;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class HelpersTest {

    @Test
    void requireSafeId_acceptsValidIdsAndRejectsUnsafeOnes() {
        assertThat(Helpers.requireSafeId("conv_123-ABC")).isEqualTo("conv_123-ABC");

        assertThatThrownBy(() -> Helpers.requireSafeId(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Helpers.requireSafeId(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Helpers.requireSafeId("conv' OR '1'='1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Helpers.requireSafeId("a".repeat(65)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deterministicId_isStableForSameInputsAndDiffersWhenAnyInputChanges() {
        String id1 = Helpers.deterministicId("c1", "policy.pdf", 1, "chunk text");
        String id2 = Helpers.deterministicId("c1", "policy.pdf", 1, "chunk text");
        String idDifferentIndex = Helpers.deterministicId("c1", "policy.pdf", 2, "chunk text");

        assertThat(id1).isEqualTo(id2);
        assertThat(id1).isNotEqualTo(idDifferentIndex);
    }

    @Test
    void sanitizeFilename_stripsPathsControlCharsAndTruncatesLongNames() {
        assertThat(Helpers.sanitizeFilename("../../secret/return-policy.pdf")).isEqualTo("return-policy.pdf");
        assertThat(Helpers.sanitizeFilename("C:\\Users\\docs\\notes\n.txt")).isEqualTo("notes .txt");
        assertThat(Helpers.sanitizeFilename("   ")).isEqualTo("document");
        assertThat(Helpers.sanitizeFilename(null)).isEqualTo("document");

        String veryLong = "a".repeat(120) + ".pdf";
        String sanitized = Helpers.sanitizeFilename(veryLong);
        assertThat(sanitized).hasSize(100).endsWith(".pdf");
    }

    @Test
    void formatContextAndToSources_numberChunksConsistently() {
        Document doc1 = new Document("Electronics can be returned within 7 days.",
                Map.of("source_file", "return-policy.pdf", "chunk_index", 1.0, "chunk_total", 3.0));
        Document doc2 = new Document("Gift cards and e-books are non-returnable.",
                Map.of("source_file", "return-policy.pdf", "chunk_index", 2, "chunk_total", 3));

        String context = Helpers.formatContext(List.of(doc1, doc2));
        assertThat(context)
                .contains("[1] return-policy.pdf | chunk 1 of 3\nElectronics can be returned within 7 days.")
                .contains("\n\n---\n\n[2] return-policy.pdf | chunk 2 of 3\nGift cards and e-books are non-returnable.");

        List<SourceInfo> sources = Helpers.toSources(List.of(doc1, doc2));
        assertThat(sources).hasSize(2);
        assertThat(sources.get(0)).isEqualTo(
                new SourceInfo(1, "return-policy.pdf", 1, 3, "Electronics can be returned within 7 days."));
        assertThat(sources.get(1).number()).isEqualTo(2);
        assertThat(sources.get(1).chunk()).isEqualTo(2);
    }
}
