# Lumen — Multimodal RAG Studio

An enterprise-grade **Multimodal Retrieval-Augmented Generation (RAG)** and **Agentic AI** assistant built with **Java 21**, **Spring Boot**, and **Spring AI**. Designed for intelligent document question-answering, visual analysis, and real-time tool execution with low-latency **Server-Sent Events (SSE)** streaming.

---

## Key Features

- **Multimodal AI Interactions:** Supports text queries, image analysis, and document-based question answering powered by **OpenAI** and **Gemini** vision/chat models.
- **End-to-End RAG Pipeline:** Handles automated document ingestion, semantic chunking, vector embedding generation, and context-aware retrieval using **Pinecone Vector DB**.
- **Real-Time SSE Streaming & Source Citations:** Streams token-by-token responses over **Server-Sent Events (SSE)** along with structured source references for verifiable, grounded answers.
- **Agentic Tool Calling (`@Tool`):** Dynamically invokes external tools—including **Tavily Search** and **Weather API** via Spring `RestClient`—to fetch real-time web information, news, and weather updates.
- **Persistent Chat Memory:** Maintains multi-turn conversational context across user sessions.
- **Built-in RAG Evaluation Suite:** Includes automated evaluation tests to measure retrieval accuracy and response quality across baseline and tuned configurations.

---

## System Architecture

```mermaid
flowchart LR
    U[User / UI Client] -->|Text, Image, PDF| API[Spring Boot REST & SSE API]
    API --> ING[Ingestion & Chunking Service]
    ING --> EMB[Spring AI Embedding Model]
    EMB --> VDB[(Pinecone Vector DB)]
    
    API --> ORCH[Chat & Agent Orchestrator]
    ORCH <-->|Semantic Retrieval| VDB
    ORCH <-->|@Tool Calling| TOOLS[Tavily Search & Weather API]
    ORCH <-->|Chat Memory| MEM[(Conversation Context)]
    ORCH -->|Multimodal Prompt| LLM[OpenAI / Gemini Vision LLM]
    LLM -->|Token Stream + Citations| API
    API -->|SSE Stream| U
```

---

## Tech Stack

- **Language & Core:** Java (17/21), Functional Programming (Streams API, Optional)
- **Framework:** Spring Boot, Spring MVC, Spring AI
- **GenAI & Agentic AI:** RAG, Vector Embeddings, Multimodal LLMs (OpenAI, Gemini), Tool Calling (`@Tool`), SSE Streaming
- **Vector Database:** Pinecone
- **HTTP & Integrations:** Spring `RestClient`, Tavily Search API, Weather API
- **Build & Testing:** Maven, JUnit 5

---

## Project Structure

```text
src/main/java/com/mmda/MultiModalApplication/
├── api/            # REST & SSE streaming controllers (ChatController, DocumentController)
├── chunking/       # Document parsing and text chunking strategies
├── config/         # Spring AI ChatClient, Embedding, and Memory configurations
├── dto/            # Structured streaming chunks and API response records
├── embedding/      # Vector embedding generation services
├── exception/      # Centralized exception handling
├── ingestion/      # Document ingestion and indexing pipelines
├── llm/            # LLM client abstractions
├── prompts/        # System prompt templates for grounded RAG responses
├── retrieval/      # Semantic search and context retrieval logic
├── service/        # Core orchestration for chat and document workflows
├── tools/          # Spring AI @Tool implementations (WebSearchTool, WeatherTool)
└── vectordb/       # Pinecone vector store integration and document registry
```

---

## Getting Started

### Prerequisites
- **Java 17** or **Java 21**
- **Maven 3.8+**
- API Keys for **OpenAI / Gemini**, **Pinecone**, and **Tavily**

### Configuration
Set the required API keys as environment variables (never hardcode keys in `application.yaml`):

```bash
export OPENAI_API_KEY="your-openai-api-key"
export PINECONE_API_KEY="your-pinecone-api-key"
export TAVILY_API_KEY="your-tavily-api-key"
export WEATHER_API_KEY="your-weather-api-key"
```

### Build & Run
```bash
git clone https://github.com/akash9721/multimodal-rag-studio.git
cd multimodal-rag-studio
mvn spring-boot:run
```

---

## Author

**Akash Kumar** — Java Backend Developer | Spring Boot & GenAI  
- **GitHub:** [github.com/akash9721](https://github.com/akash9721)
- **LinkedIn:** [https://linkedin.com](https://linkedin.com)
