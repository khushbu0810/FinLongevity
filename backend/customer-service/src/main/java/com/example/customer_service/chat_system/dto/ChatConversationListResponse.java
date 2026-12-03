
package com.example.customer_service.chat_system.dto;

import com.example.customer_service.chat_system.model.ConversationType;

import java.time.Instant;
import java.util.UUID;

public record ChatConversationListResponse(
        UUID conversationId,
        ConversationType conversationType,
        String title,
        String participantUserId,
        String participantName,
        boolean participantOnline,
        Instant createdAt,
        Instant lastMessageAt,
        String lastMessagePreview,
        long unreadCount,
        int memberCount,
        int onlineMemberCount
) {}
