package com.example.customer_service.chat_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateGroupConversationRequest(

        @NotBlank(message = "Group name is required")
        @Size(max = 100, message = "Group name cannot exceed 100 characters")
        String title,

        @NotEmpty(message = "At least one member is required")
        @Size(max = 100, message = "A group cannot have more than 100 members")
        List<@NotBlank String> memberUserIds

) {}