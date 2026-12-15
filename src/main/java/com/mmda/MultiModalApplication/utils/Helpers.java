package com.mmda.MultiModalApplication.utils;

import org.springframework.ai.document.Document;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Small reusable helpers (utility class: never instantiated, only static methods).
 */
public final class Helpers {

    /** Conversation ids go into a Pinecone filter, so only safe characters are allowed. */
    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private Helpers() {
    }

    /** @throws IllegalArgumentException if the id contains anything other than letters, digits, _ or - */
    public static String requireSafeId(String conversationId) {
        if (conversationId == null || !SAFE_ID.matcher(conversationId).matches()) {
            throw new IllegalArgumentException("Invalid conversationId");
        }
        return conversationId;
    }

    /**
     * Stable id for a chunk. The same conversation + file + position + text always gives the SAME id,
     * so uploading the same file again overwrites its vectors instead of duplicating them.
     */
    public static String deterministicId(String conversationId, String filename, int index, String text) {
        String key = conversationId + "_" + filename + "_" + index + "_" + text;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** File names are placed in prompts and metadata: remove paths and control characters. */
    public static String sanitizeFilename(String filename) {
        String name = filename == null ? "document" : filename.replaceAll("\\p{Cntrl}", " ").trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.length() > 100) {
            name = name.substring(name.length() - 100);   // keep the end so the extension survives
        }
        return name.isBlank() ? "document" : name;
    }

    /** Joins retrieved chunks into ONE context string, each labelled with its source file. */
    public static String formatContext(List<Document> chunks) {
        return chunks.stream().map(Helpers::label).collect(Collectors.joining("\n\n---\n\n"));
    }

    private static String label(Document chunk) {
        Map<String, Object> md = chunk.getMetadata();
        Object file = md.get("source_file");
        Object index = md.get("chunk_index");   // Pinecone may return numbers as Double (3.0)
        Object total = md.get("chunk_total");
        String header = "[Source: " + (file == null ? "document" : file);
        if (index instanceof Number i && total instanceof Number t) {
            header += " | chunk " + i.intValue() + " of " + t.intValue();
        }
        return header + "]\n" + chunk.getText();
    }
}
