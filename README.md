# Lumen — Multimodal RAG Studio

An enterprise-grade **Multimodal Retrieval-Augmented Generation (RAG)** and **Agentic AI** assistant built with **Java 21**, **Spring Boot**, and **Spring AI**. Designed for intelligent document question-answering, visual analysis, verifiable source citations, and real-time tool execution with low-latency **Server-Sent Events (SSE)** streaming.

---

## Key Features

- **Multimodal AI Interactions:** Supports text queries, image vision analysis (`PNG`, `JPEG`, `WebP`, `GIF`), and document Q&A powered by **Google Gemini** (`gemini-3.1-flash-lite-preview` & `gemini-embedding-001`).
- **End-to-End RAG Pipeline:** Parses `PDF`, `DOCX`, `TXT`, `MD`, `CSV`, `PPTX`, and `XLSX` via Apache Tika, splits by token count, generates 2048-dimensional embeddings, and enforces per-conversation metadata isolation in **Pinecone Vector DB**.
- **Clickable Source Citations & Sentence Highlighting:** Multiplexes structured `SourceInfo` metadata over SSE alongside token-by-token responses, rendering inline `[1]`, `[2]` citations with expandable chunk previews and rare-word sentence highlighting.
- **Agentic Tool Calling (`@Tool`):** Dynamically invokes external tools—including **Tavily Search** (`topic="news"` & `general`) and **WeatherAPI** via Spring `RestClient` with explicit connect/read timeouts and graceful fallbacks.
- **Persistent Chat Memory:** Maintains multi-turn conversational context per session while keeping retrieved excerpts out of long-term memory to prevent token bloat.
- **Automated RAG Evaluation & 3-Layer Test Suite:** Includes a 41-question live RAG evaluation harness (`RagEvaluationTest`) plus 29 offline JUnit 5, Mockito, and `@WebMvcTest` tests validated by GitHub Actions CI and JaCoCo coverage.

---

## System Architecture

```mermaid
flowchart LR
    U[User / UI Client] -->|Text, Image, Document| API[Spring Boot REST & SSE API]
    API --> ING[Ingestion & Chunking Service]
    ING --> EMB[Gemini Embedding Model 2048d]
    EMB --> VDB[(Pinecone Vector DB)]
    
    API --> ORCH[Chat & Agent Orchestrator]
    ORCH <-->|Metadata-Filtered Retrieval| VDB
    ORCH <-->|@Tool Calling| TOOLS[Tavily Search & Weather API]
    ORCH <-->|Chat Memory| MEM[(Conversation Context)]
    ORCH -->|Multimodal Prompt| LLM[Gemini Vision & Chat LLM]
    LLM -->|SSE Token Stream + Citations| API
    API -->|SSE Stream| U
```

---

## RAG Evaluation Benchmarks

Evaluated using `RagEvaluationTest` across **41 questions** (`EASY`, `PARAPHRASE`, `REASONING`, `VERSION`, `MULTI`, and `NOT_IN_DOC` refusals):

| Configuration | Chunk Size | Top-K | Total Chunks | Retrieval Hit-Rate | Overall Accuracy |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Baseline** | `400` | `5` | 3 | 100% (33/33) | **98% (40/41)** |
| **Run A (Tuned)** | `150` | `3` | 6 | **100% (33/33)** | **93% (38/41)** |
| **Run B (Strict)** | `100` | `2` | 10 | 94% (31/33) | 95% (39/41) |

---

## Testing & Code Coverage

- **29 Offline Tests (`mvn test`):**
    - **Unit Tests (JUnit 5 + Mockito):** `HelpersTest`, `DocumentChunkerTest`, `IngestionServiceTest`, `RetrieverTest`, `ChatServiceTest`, and `ChunkInspectionTest`.
    - **Mock HTTP Tool Tests:** `WebSearchToolTest` and `WeatherToolTest` using embedded `HttpServer` to verify JSON parsing and HTTP 4xx/5xx resilience.
    - **Web Slice Tests (`@WebMvcTest` + `MockMvc`):** `ChatControllerTest` verifying multipart uploads, SSE streaming payloads, HTTP 204 deletes, and error mapping.
- **JaCoCo Coverage:** **93%–100%** instruction coverage across `retrieval`, `chunking`, `ingestion`, `tools`, `utils`, and `dto` layers.
- **CI/CD:** Automated build and offline test execution on every push via **GitHub Actions** (`.github/workflows/ci.yml`).

---

## Tech Stack

- **Language & Core:** Java 21, Functional Programming (Streams API, Records, Optional)
- **Framework:** Spring Boot, Spring MVC, Spring AI (Google GenAI)
- **GenAI & Agentic AI:** RAG, Vector Embeddings (`2048d`), Multimodal Vision, Tool Calling (`@Tool`), SSE Streaming
- **Vector Database:** Pinecone
- **HTTP & Integrations:** Spring `RestClient`, Tavily Search API, WeatherAPI
- **Build & Testing:** Maven, JUnit 5, Mockito, `@WebMvcTest`, JaCoCo, GitHub Actions

---

## Project Structure

```text
src/
├── main/java/com/mmda/MultiModalApplication/
│   ├── api/            # REST & SSE streaming controllers (ChatController, DocumentController)
│   ├── chunking/       # Token-based document chunking (DocumentChunker)
│   ├── config/         # Spring AI ChatClient, Memory, and RagProperties
│   ├── dto/            # Streaming chunks (ChatChunk) and citation records (SourceInfo)
│   ├── embedding/      # Vector embedding generation services
│   ├── exception/      # Centralized exception handling
│   ├── ingestion/      # Apache Tika loader and Pinecone ingestion pipeline
│   ├── llm/            # Gemini LLM client and tool registration
│   ├── prompts/        # Grounded RAG and citation prompt templates
│   ├── retrieval/      # Metadata-filtered semantic search (Retriever)
│   ├── service/        # Core chat and document orchestration
│   ├── tools/          # Spring AI @Tool agents (WebSearchTool, WeatherTool)
│   └── vectordb/       # Pinecone vector store integration and document registry
└── test/java/com/mmda/MultiModalApplication/
    ├── api/            # @WebMvcTest controller slice tests
    ├── chunking/       # Chunking unit tests
    ├── eval/           # 41-question RAG evaluation suite & chunk inspector
    ├── ingestion/      # Ingestion unit tests with mocked VectorStoreService
    ├── retrieval/      # Retriever unit tests
    ├── service/        # ChatService unit tests
    ├── tools/          # Mock HTTP server tests for Tavily & Weather tools
    └── utils/          # Helper and sanitization unit tests
```

---

## Getting Started

### Prerequisites
- **Java 21** and **Maven 3.8+**
- API Keys for **Google Gemini**, **Pinecone**, **Tavily**, and **WeatherAPI**

### Configuration
Create a `.env` file in the project root (or export environment variables):

```properties
GEMINI_API_KEY=your-gemini-api-key
PINECONE_API_KEY=your-pinecone-api-key
TAVILY_API_KEY=your-tavily-api-key
WEATHER_API_KEY=your-weatherapi-key
```

### Run Application & Tests
```bash
# Clone the repository
git clone https://github.com/akash9721/multimodal-rag-studio.git
cd multimodal-rag-studio

# Run offline unit & WebMvc tests + JaCoCo coverage report
mvn clean test

# Start the application (http://localhost:8890)
mvn spring-boot:run

# Run the live 41-question RAG evaluation benchmark
mvn test -Drag.eval=true -Drag.eval.delayMs=5000
```

---

## Author

**Akash Kumar** — Java Backend Developer | Spring Boot & GenAI
- **GitHub:** [github.com/akash9721](https://github.com/akash9721)
- **LinkedIn:** [https://linkedin.com](https://www.linkedin.com)
