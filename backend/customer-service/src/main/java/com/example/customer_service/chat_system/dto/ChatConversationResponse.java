package com.example.customer_service.chat_system.dto;

import com.example.customer_service.chat_system.model.ConversationType;

import java.util.UUID;

public record ChatConversationResponse(
        UUID conversationId,
        ConversationType conversationType
) {}