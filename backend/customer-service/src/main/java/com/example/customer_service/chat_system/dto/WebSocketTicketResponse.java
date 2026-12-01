package com.example.customer_service.chat_system.dto;

public record WebSocketTicketResponse(
        String ticket,
        long expiresInSeconds
) {
}
