package com.mmda.MultiModalApplication.api;

import com.mmda.MultiModalApplication.dto.ChatChunk;
import com.mmda.MultiModalApplication.dto.SourceInfo;
import com.mmda.MultiModalApplication.exception.DocumentProcessingException;
import com.mmda.MultiModalApplication.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private ChatService chatService;

    @Test
    void postChat_returnsJsonResponseWithConversationIdAndReply() throws Exception {
        when(chatService.chat(eq("conv-1"), eq("Hello"), isNull(), isNull(), isNull()))
                .thenReturn("Hi! How can I help?");

        mockMvc.perform(multipart("/api/chat")
                        .param("message", "Hello")
                        .param("conversationId", "conv-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("conv-1"))
                .andExpect(jsonPath("$.reply").value("Hi! How can I help?"));
    }

    @Test
    void postChatStream_streamsSourcesAndTextChunksOverSse() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policy.pdf", "application/pdf", "dummy".getBytes(StandardCharsets.UTF_8));

        SourceInfo src = new SourceInfo(1, "policy.pdf", 1, 3, "7 days return window");
        when(chatService.chatStream(eq("conv-1"), eq("Return days?"), any(), eq("application/pdf"), eq("policy.pdf")))
                .thenReturn(Flux.just(
                        ChatChunk.ofSources(List.of(src)),
                        ChatChunk.text("7 days [1].")
                ));

        mockMvc.perform(multipart("/api/chat/stream")
                        .file(file)
                        .param("message", "Return days?")
                        .param("conversationId", "conv-1")
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("policy.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("7 days [1].")));
    }

    @Test
    void postChatStream_emitsErrorChunkWhenDocumentProcessingFails() throws Exception {
        when(chatService.chatStream(anyString(), anyString(), isNull(), isNull(), isNull()))
                .thenReturn(Flux.error(new DocumentProcessingException("Pinecone down", new RuntimeException("cause"))));


        mockMvc.perform(multipart("/api/chat/stream")
                        .param("message", "Hi")
                        .param("conversationId", "conv-1")
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Pinecone down")));
    }

    @Test
    void deleteChat_clearsHistoryAndReturns204NoContent() throws Exception {
        mockMvc.perform(delete("/api/chat/conv-1"))
                .andExpect(status().isNoContent());

        verify(chatService).clearHistory("conv-1");
    }
}
