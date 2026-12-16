package com.mmda.MultiModalApplication.dto;

import java.util.List;

/**
 * One event of the streamed answer. Sent as JSON so spaces and line breaks are preserved.
 * Exactly one field is filled:
 *   content  a piece of the answer text
 *   error    a message for the user (errors travel as data because the HTTP status is already sent)
 *   sources  the passages used for retrieval, sent once before the first piece of text
 */
public record ChatChunk(String content, String error, List<SourceInfo> sources) {

    public static ChatChunk text(String content) {
        return new ChatChunk(content, null, null);
    }

    public static ChatChunk error(String message) {
        return new ChatChunk(null, message, null);
    }

    public static ChatChunk ofSources(List<SourceInfo> sources) {
        return new ChatChunk(null, null, sources);
    }
}
