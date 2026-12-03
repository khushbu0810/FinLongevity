package com.example.customer_service.chat_system.dto;

public record ChatTypingEvent(
        String userId,
        boolean typing
) {
}