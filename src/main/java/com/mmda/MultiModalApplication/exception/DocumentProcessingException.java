package com.mmda.MultiModalApplication.exception;

/**
 * Thrown when indexing or searching documents fails (embedding model or Pinecone problem).
 * The message is written for the end user; the original cause is kept for the log.
 */
public class DocumentProcessingException extends RuntimeException {

    public DocumentProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
