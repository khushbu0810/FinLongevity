package com.example.customer_service.chat_system.dto;

import com.example.customer_service.chat_system.model.ChatParticipantRole;
import com.example.customer_service.chat_system.model.ChatParticipantRole;

import java.time.Instant;
import java.time.LocalDateTime;

public record ChatGroupMemberResponse(
        String userId,
        String name,
        ChatParticipantRole role,
        boolean online,
        Instant joinedAt
) {
}