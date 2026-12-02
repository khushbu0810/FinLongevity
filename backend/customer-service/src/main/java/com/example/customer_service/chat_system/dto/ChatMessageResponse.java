
package com.example.customer_service.chat_system.dto;

import com.example.customer_service.chat_system.model.MessageType;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
        UUID messageId,
        UUID conversationId,
        String senderId,
        String content,
        MessageType messageType,
        Instant createdAt,
        Instant editedAt,
        boolean deleted
) {}
