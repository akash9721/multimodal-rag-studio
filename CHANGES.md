# Project Evolution & Architecture Changelog

Base package: `com.mmda.MultiModalApplication`

| Package / Folder | Status | Key Files | Purpose |
| :--- | :--- | :--- | :--- |
| `api` | Updated | `ChatController`, `DocumentController` | REST & SSE streaming endpoints (`/api/chat/stream`), file upload, and session cleanup |
| `config` | Updated | `ChatClientConfig`, `ChatMemoryConfig`, `TextOnlyChatMemory`, `AppConfig`, `RagProperties` | Spring AI `ChatClient`, memory advisors, and typed `rag:` configuration |
| `dto` | Updated | `ChatResponse`, `ChatChunk`, `DocumentInfo`, `SourceInfo` | Streaming SSE token/citation payloads and document metadata records |
| `exception` | Updated | `GlobalExceptionHandler`, `DocumentProcessingException` | Centralized error mapping for API and SSE streams |
| `llm` | Updated | `LlmClient` | Integrates Google Gemini (`gemini-3.1-flash-lite-preview`), vision media, RAG context, and `@Tool` agents |
| `prompts` | Updated | `PromptTemplates` | Grounded RAG system prompt with strict `[1]`, `[2]` inline citation rules |
| `service` | Updated | `ChatService`, `DocumentService` | Core orchestration for multimodal chat, document lifecycle, and citation mapping |
| `ingestion` | Added | `DocumentLoader`, `IngestionService` | Apache Tika parsing → chunking → 2048d Gemini embeddings → Pinecone upsert |
| `chunking` | Added | `DocumentChunker` | Token-based splitting via `TokenTextSplitter` |
| `embeddings` | Added | `EmbeddingService` | Vector embedding generation (`gemini-embedding-001`) |
| `vectordb` | Added | `VectorStoreService`, `IndexedDocumentRegistry` | Pinecone metadata-filtered search/delete and per-conversation tracking |
| `retrieval` | Added | `Retriever` | Top-K semantic search isolated by `conversationId` |
| `tools` | Added | `WebSearchTool`, `WeatherTool` | Spring AI `@Tool` integrations (Tavily Search & WeatherAPI) with timeouts and fallbacks |
| `utils` | Added | `Helpers` | Safe ID validation, deterministic chunk UUIDs, filename sanitization, and `SourceInfo` formatting |
| `static` | Updated | `index.html` | Multimodal chat UI with SSE streaming, collapsible source pills, and sentence highlighting |
| `src/test` | Added | 8 Unit/Slice Test Classes + `RagEvaluationTest` | 29 offline JUnit 5/Mockito/`@WebMvcTest` tests + 41-question RAG evaluation harness |

### Other Updates
- **`pom.xml`:** Migrated to native `spring-ai-starter-model-google-genai`, added Pinecone vector store, Apache Tika reader, and JaCoCo coverage plugin.
- **`application.yaml`:** Configured Google GenAI (`gemini-3.1-flash-lite-preview` & `gemini-embedding-001` at `2048` dimensions), Pinecone namespace isolation, RAG tuning defaults, and external tool endpoints.
- **`.github/workflows/ci.yml`:** Added automated Maven build and offline test execution on push/PR.

### Environment Variables Required
Set these in a `.env` file in the project root (or export them in your deployment environment):
- `GEMINI_API_KEY`
- `PINECONE_API_KEY`
- `TAVILY_API_KEY`
- `WEATHER_API_KEY`
