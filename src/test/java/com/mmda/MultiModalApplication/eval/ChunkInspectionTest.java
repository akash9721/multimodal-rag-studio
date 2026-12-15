package com.mmda.MultiModalApplication.eval;

import com.mmda.MultiModalApplication.chunking.DocumentChunker;
import com.mmda.MultiModalApplication.config.RagProperties;
import com.mmda.MultiModalApplication.ingestion.DocumentLoader;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * STEP 1 of the evaluation - runs OFFLINE (no Pinecone, no API keys, no cost).
 *
 *  1. Prints how return-policy.pdf is split into chunks with the current chunk size.
 *  2. Checks every evaluation question against those chunks:
 *       OK      all phrases the answer needs are inside ONE chunk (retrieval can succeed)
 *       SPLIT   the phrases exist, but in different chunks (retrieval needs more than one chunk)
 *       MISSING a phrase is not in the PDF text at all (fix the phrase in EvalCases.java)
 *
 * Try other sizes without editing any file:  -Drag.chunk-size=250
 */
class ChunkInspectionTest {

    @Test
    void showChunksAndCheckQuestionPhrases() throws Exception {
        int chunkSize = Integer.getInteger("rag.chunk-size", 400);
        byte[] pdf = new ClassPathResource("eval/return-policy.pdf").getInputStream().readAllBytes();

        DocumentLoader loader = new DocumentLoader();
        DocumentChunker chunker = new DocumentChunker(new RagProperties(chunkSize, 5, 0.0, 5, 300));
        List<Document> chunks = chunker.chunk(loader.load("return-policy.pdf", pdf));

        System.out.println("\n===== chunk size " + chunkSize + " tokens -> " + chunks.size() + " chunks =====");
        for (int i = 0; i < chunks.size(); i++) {
            String text = chunks.get(i).getText();
            System.out.println("\n---- chunk " + (i + 1) + " of " + chunks.size() + " (" + text.length() + " chars) ----");
            System.out.println(text);
        }

        String everything = chunks.stream().map(Document::getText).collect(Collectors.joining("\n"));
        int ok = 0, split = 0, missing = 0;
        System.out.println("\n===== question check =====");
        for (EvalCase c : EvalCases.ALL) {
            if (c.expectRefusal()) {
                continue;
            }
            boolean together = chunks.stream().anyMatch(ch -> EvalText.containsAll(ch.getText(), c.retrievalAll()));
            if (together) {
                ok++;
                continue;
            }
            List<String> absent = c.retrievalAll().stream()
                    .filter(p -> !EvalText.containsAll(everything, List.of(p))).toList();
            if (absent.isEmpty()) {
                split++;
                System.out.println("SPLIT   " + c.id() + "  facts are spread over several chunks: " + c.question());
            } else {
                missing++;
                System.out.println("MISSING " + c.id() + "  phrase(s) not in the PDF text " + absent + ": " + c.question());
            }
        }
        System.out.println("\nOK=" + ok + "  SPLIT=" + split + "  MISSING=" + missing
                + "   (chunk size " + chunkSize + ")");

        assertFalse(chunks.isEmpty());
    }
}
