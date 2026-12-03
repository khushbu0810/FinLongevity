package com.example.customer_service.chat_system.events;

import java.time.Instant;

public record ChatPresenceEvent(
        String userId,
        boolean online,
        Instant timestamp
) {
}