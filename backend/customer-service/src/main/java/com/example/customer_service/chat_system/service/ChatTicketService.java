
package com.example.customer_service.chat_system.service;

import com.example.customer_service.chat_system.dto.WebSocketTicketPayload;
import com.example.customer_service.chat_system.dto.WebSocketTicketResponse;
import com.example.customer_service.config.GatewayUserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Service
public class ChatTicketService {

    private static final String TICKET_PREFIX = "finlongevity:ws-ticket:";

    private static final long TICKET_TTL_SECONDS = 30;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ChatTicketService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public WebSocketTicketResponse createTicket(
            GatewayUserPrincipal principal)
            throws JsonProcessingException {

        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);

        String ticket = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        WebSocketTicketPayload payload =
                new WebSocketTicketPayload(
                        principal.userId(),
                        principal.email(),
                        principal.role()
                );

        String redisValue =
                objectMapper.writeValueAsString(payload);

        redisTemplate.opsForValue().set(
                TICKET_PREFIX + ticket,
                redisValue,
                Duration.ofSeconds(TICKET_TTL_SECONDS)
        );

        return new WebSocketTicketResponse(
                ticket,
                TICKET_TTL_SECONDS
        );
    }
}
