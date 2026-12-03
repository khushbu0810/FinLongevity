package com.example.customer_service.chat_system.dto;

import com.example.customer_service.chat_system.model.MessageType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendChatMessageRequest(

        @NotBlank
        @Size(max = 5000)
        String content,

        @NotNull
        MessageType messageType

) {}