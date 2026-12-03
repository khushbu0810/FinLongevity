package com.example.customer_service.chat_system.events;

public record ChatTypingEvent(
        String userId,
        boolean typing
) {
}