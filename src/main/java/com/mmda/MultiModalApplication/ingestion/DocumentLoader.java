package com.mmda.MultiModalApplication.ingestion;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * STEP 1 - INGESTION (loading raw data).
 * Turns an uploaded file into Document objects (text + metadata).
 *
 * Uses Apache Tika (via Spring AI's TikaDocumentReader), so ONE code path reads
 * PDF, Word, PowerPoint, Excel, HTML, TXT, MD, CSV ...
 * (Your rag-ecommerce-support project used PagePdfDocumentReader, which reads PDF only.)
 */
@Component
public class DocumentLoader {

    /** Extensions accepted as "documents". Images are handled separately by the vision flow. */
    private static final Set<String> SUPPORTED_EXTENSIONS =
            Set.of("pdf", "doc", "docx", "txt", "md", "csv", "rtf", "html", "htm", "pptx", "xlsx");

    public static boolean isSupported(String filename) {
        if (filename == null) {
            return false;
        }
        int dot = filename.lastIndexOf('.');
        return dot >= 0 && SUPPORTED_EXTENSIONS.contains(filename.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /**
     * @return the file as Documents (never empty)
     * @throws IllegalArgumentException with a user-friendly message if nothing can be read
     */
    public List<Document> load(String filename, byte[] bytes) {
        // A ByteArrayResource has no file name, so we supply one (helps Tika pick the parser).
        Resource resource = new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };

        List<Document> parts;
        try {
            parts = new TikaDocumentReader(resource).read();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(
                    "Could not read \"" + filename + "\". The file may be damaged or password-protected.");
        }

        List<Document> withText = parts.stream()
                .filter(d -> d.getText() != null && !d.getText().isBlank())
                .filter(Objects::nonNull)
                .toList();

        if (withText.isEmpty()) {
            throw new IllegalArgumentException("No readable text found in \"" + filename
                    + "\". If it is a scanned PDF, upload a page as an image instead.");
        }
        return withText;
    }
}
