
package com.example.identity_service.dto;

import jakarta.validation.constraints.NotBlank;

public record OAuthExchangeRequest(
        @NotBlank(message = "OAuth code is required")
        String code
) {
}
