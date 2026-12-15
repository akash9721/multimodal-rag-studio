package com.mmda.MultiModalApplication.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

/**
 * Wraps another ChatMemory and removes image attachments before saving.
 * The model still SEES the image on the turn it is sent; it is just not replayed later.
 */
public class TextOnlyChatMemory implements ChatMemory {

    private final ChatMemory delegate;

    public TextOnlyChatMemory(ChatMemory delegate) {
        this.delegate = delegate;
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        delegate.add(conversationId, messages.stream().map(this::withoutImage).toList());
    }

    @Override
    public List<Message> get(String conversationId) {
        return delegate.get(conversationId);
    }

    @Override
    public void clear(String conversationId) {
        delegate.clear(conversationId);
    }

    /** Replaces a user message that has media by a plain-text message with a short note. */
    private Message withoutImage(Message message) {
        if (message instanceof UserMessage user && user.getMedia() != null && !user.getMedia().isEmpty()) {
            return UserMessage.builder()
                    .text(user.getText() + "\n[The user attached an image here. It is no longer available.]")
                    .build();
        }
        return message;
    }
}
