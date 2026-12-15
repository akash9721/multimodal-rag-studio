# What changed (RAG added to MultiModalApplication)

Base package: com.mmda.MultiModalApplication

| Package | Status | Files | Purpose |
|---|---|---|---|
| api | RENAMED from controller | ChatController, DocumentController (new) | HTTP only: chat, streaming chat, document list/upload |
| config | changed | ChatClientConfig, ChatMemoryConfig, TextOnlyChatMemory, AppConfig, RagProperties (new) | beans + typed `rag:` settings |
| dto | changed | ChatResponse, ChatChunk, DocumentInfo (new) | JSON shapes |
| exception | changed | GlobalExceptionHandler, DocumentProcessingException (new) | clean JSON errors |
| llm | changed | LlmClient | talks to the chat model; accepts image + document context |
| prompts | changed | PromptTemplates | default prompt + document (RAG) prompt |
| service | changed | ChatService, DocumentService (new) | orchestration: image / document / retrieval |
| ingestion | NEW | DocumentLoader, IngestionService | read file (Tika) -> chunk -> embed -> Pinecone |
| chunking | NEW | DocumentChunker | TokenTextSplitter |
| embeddings | NEW | EmbeddingService | text -> vector (debug helper) |
| vectordb | NEW | VectorStoreService, IndexedDocumentRegistry | Pinecone add/search/delete + per-chat document list |
| retrieval | NEW | Retriever | embedding search limited to one conversation |
| utils | NEW | Helpers | ids, file-name cleaning, context formatting |

Also changed: pom.xml (+ pinecone starter, + tika reader), application.yaml (+ embedding, pinecone, rag), static/index.html.

Environment variables needed: OPENROUTER_API_KEY, PINECONE_API_KEY (or put them in a .env file in the project root).
