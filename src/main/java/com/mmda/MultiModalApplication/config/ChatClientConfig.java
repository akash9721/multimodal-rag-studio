package com.mmda.MultiModalApplication.config;

import com.mmda.MultiModalApplication.prompts.PromptTemplates;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatClientConfig {

    /**
     * One shared ChatClient with:
     *  - a default system prompt (the assistant's rules)
     *  - chat memory (so follow-up questions work)
     */
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                 ChatMemory chatMemory,
                                 PromptTemplates promptTemplates) {
        return builder
                .defaultSystem(promptTemplates.getSystemPrompt())
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }
}
