package com.example.customer_service.chat_system.dto;

public record WebSocketTicketPayload(
        String userId,
        String email,
        String role
) {
}
