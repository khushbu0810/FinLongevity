
package com.example.customer_service.chat_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AddGroupMembersRequest(

        @NotEmpty(message = "At least one member is required")
        @Size(max = 100, message = "Maximum 100 members can be added at once")
        List<@NotBlank(message = "Member user ID cannot be blank") String> memberUserIds

) {
}
