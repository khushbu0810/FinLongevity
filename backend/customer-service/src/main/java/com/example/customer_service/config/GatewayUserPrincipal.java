package com.example.customer_service.config;
import java.security.Principal;

public record GatewayUserPrincipal(
        String userId, String email, String role) implements Principal {

    @Override
    public String getName() {
        return userId;
    }
}
