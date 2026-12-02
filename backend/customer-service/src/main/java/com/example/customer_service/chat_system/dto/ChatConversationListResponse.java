package com.example.customer_service.chat_system.dto;

import com.example.customer_service.chat_system.model.ConversationType;

import java.time.Instant;
import java.util.UUID;

public record ChatConversationListResponse(
        UUID conversationId,
        ConversationType conversationType,
        String title,
        Instant createdAt,
        Instant lastMessageAt,
        long unreadCount
) {}