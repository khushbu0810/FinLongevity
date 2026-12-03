package com.example.customer_service.chat_system.dto;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageReceiptResponse(
        UUID messageId,
        String userId,
        Instant deliveredAt,
        Instant readAt
) {}