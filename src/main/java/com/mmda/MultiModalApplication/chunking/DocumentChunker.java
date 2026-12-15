package com.mmda.MultiModalApplication.chunking;

import com.mmda.MultiModalApplication.config.RagProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * STEP 2 - CHUNKING (splitting big text into small pieces).
 *
 * WHY: an embedding of a whole 20-page file would be too vague, and the LLM would receive
 * far too much text. Small chunks about ONE topic give precise search matches and low cost.
 * TokenTextSplitter cuts by TOKENS (what the model really counts), not by characters.
 */
@Component
public class DocumentChunker {

    private final TokenTextSplitter splitter;

    public DocumentChunker(RagProperties props) {
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(props.chunkSize())   // target size of each chunk in tokens
                .build();
    }

    /** Splits documents into chunk documents; the metadata of the parent is copied to each chunk. */
    public List<Document> chunk(List<Document> pages) {
        return splitter.apply(pages);
    }
}
