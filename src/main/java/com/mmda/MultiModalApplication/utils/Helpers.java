package com.mmda.MultiModalApplication.utils;

import com.mmda.MultiModalApplication.dto.SourceInfo;
import org.springframework.ai.document.Document;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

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

    /**
     * Joins retrieved chunks into ONE context string. Every chunk gets a NUMBER ("Source 1", "Source 2" ...)
     * so the model can cite it as [1], [2] in its answer. The numbers match toSources(), which the GUI uses.
     */
    public static String formatContext(List<Document> chunks) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            if (i > 0) {
                sb.append("\n\n---\n\n");
            }
            sb.append(label(i + 1, chunks.get(i))).append('\n').append(chunks.get(i).getText());
        }
        return sb.toString();
    }

    /** The same chunks as small objects for the GUI (file, position, short excerpt), numbered like formatContext(). */
    public static List<SourceInfo> toSources(List<Document> chunks) {
        List<SourceInfo> out = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Document chunk = chunks.get(i);
            Map<String, Object> md = chunk.getMetadata();
            Object file = md.get("source_file");
            Object index = md.get("chunk_index");   // Pinecone may return numbers as Double (3.0)
            Object total = md.get("chunk_total");
            out.add(new SourceInfo(
                    i + 1,
                    file == null ? "document" : String.valueOf(file),
                    index instanceof Number n ? n.intValue() : 0,
                    total instanceof Number t ? t.intValue() : 0,
                    excerpt(chunk.getText())));
        }
        return out;
    }

    private static String label(int number, Document chunk) {
        Map<String, Object> md = chunk.getMetadata();
        Object file = md.get("source_file");
        Object index = md.get("chunk_index");
        Object total = md.get("chunk_total");
        String header = "[" + number + "] " + (file == null ? "document" : file);
        if (index instanceof Number i && total instanceof Number t) {
            header += " | chunk " + i.intValue() + " of " + t.intValue();
        }
        return header;
    }

    private static String excerpt(String text) {
        if (text == null) {
            return "";
        }
        String t = text.replaceAll("\\s+", " ").trim();
        return t.length() > 1500 ? t.substring(0, 1500) + "..." : t;
    }
}
