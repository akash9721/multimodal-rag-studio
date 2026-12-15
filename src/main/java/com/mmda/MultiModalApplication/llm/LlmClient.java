package com.mmda.MultiModalApplication.llm;

import com.mmda.MultiModalApplication.prompts.PromptTemplates;
import com.mmda.MultiModalApplication.tools.WeatherTool;
import com.mmda.MultiModalApplication.tools.WebSearchTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;

/**
 * The ONLY class that talks to the chat model.
 * It can attach an image (vision), document excerpts (RAG context), or live tools (weather/web search).
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final ChatClient chatClient;
    private final PromptTemplates promptTemplates;
    private final WebSearchTool webSearchTool;
    private final WeatherTool weatherTool;

    public LlmClient(ChatClient chatClient,
                     PromptTemplates promptTemplates,
                     WebSearchTool webSearchTool,
                     WeatherTool weatherTool) {
        this.chatClient = chatClient;
        this.promptTemplates = promptTemplates;
        this.webSearchTool = webSearchTool;
        this.weatherTool = weatherTool;
    }

    /** Waits for the complete answer. */
    public String generate(String conversationId, String text, Resource image, MimeType mimeType,
                           String documentContext) {
        try {
            return buildRequest(conversationId, text, image, mimeType, documentContext)
                    .call()
                    .content();
        } catch (Exception e) {
            log.error("Gemini chat error -> message={}, cause={}",
                    e.getMessage(), e.getCause() != null ? e.getCause().toString() : "none", e);
            throw e;
        }
    }

    /** Returns the answer piece by piece (used for streaming to the browser). */
    public Flux<String> stream(String conversationId, String text, Resource image, MimeType mimeType,
                               String documentContext) {
        return buildRequest(conversationId, text, image, mimeType, documentContext)
                .stream()
                .content()
                .doOnError(e -> log.error("stream error", e));
    }

    private ChatClient.ChatClientRequestSpec buildRequest(String conversationId, String text, Resource image,
                                                          MimeType mimeType, String documentContext) {
        ChatClient.ChatClientRequestSpec spec = chatClient.prompt();

        // Document excerpts go into the SYSTEM prompt for this request only.
        // System messages are not saved in chat memory, so old excerpts never pile up.
        if (documentContext != null && !documentContext.isBlank()) {
            spec = spec.system(s -> s.text(promptTemplates.getDocumentSystemPrompt())
                    .param("documentContext", documentContext));
        } else {
            // Live tools only when no uploaded document is being queried.
            // The system prompt is built per request, so the date and time are always fresh.
            spec = spec.system(promptTemplates.getSystemPrompt() + promptTemplates.getToolRules())
                    .tools(webSearchTool, weatherTool);
        }

        return spec
                .user(u -> {
                    u.text(text);
                    if (image != null) {
                        u.media(mimeType, image);
                    }
                })
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId));
    }
}
