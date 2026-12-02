package com.example.customer_service.chat_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DirectConversationRequest(

        @NotBlank(message = "Recipient user ID is required")
        @Size(max = 100)
        String recipientUserId

) {}