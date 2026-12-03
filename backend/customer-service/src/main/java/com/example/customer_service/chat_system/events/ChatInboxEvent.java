package com.example.customer_service.chat_system.events;

import com.example.customer_service.chat_system.model.MessageType;

import java.time.Instant;
import java.util.UUID;

public record ChatInboxEvent(
        UUID conversationId,
        UUID messageId,
        String recipientUserId,
        String senderId,
        String content,
        MessageType messageType,
        Instant createdAt,
        long unreadCount
) {
}