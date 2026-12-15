package com.mmda.MultiModalApplication.dto;

/**
 * One piece of a streamed answer. Sent as JSON so spaces and line breaks are preserved,
 * and so an error can be reported in the middle of a stream.
 */
public record ChatChunk(String content, String error) {

    public static ChatChunk text(String content) {
        return new ChatChunk(content, null);
    }

    public static ChatChunk error(String message) {
        return new ChatChunk(null, message);
    }
}
