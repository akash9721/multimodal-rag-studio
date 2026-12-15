package com.mmda.MultiModalApplication.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatMemoryConfig {

    /**
     * Our own ChatMemory bean replaces the auto-configured one.
     * It keeps the last 20 messages per conversation, but never stores image bytes
     * (see TextOnlyChatMemory), so old images are not sent again with every new question.
     */
    @Bean
    public ChatMemory chatMemory() {
        ChatMemory window = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();
        return new TextOnlyChatMemory(window);
    }
}
