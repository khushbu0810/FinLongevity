
package com.example.api_gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class WebSocketTicketValidator {

    private static final String TICKET_PREFIX = "finlongevity:ws-ticket:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public WebSocketTicketValidator(
            ReactiveStringRedisTemplate redisTemplate,
            ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public Mono<WebSocketTicketPayload> consumeTicket(String ticket) {

        if (ticket == null || ticket.isBlank()) {
            return Mono.empty();
        }

        return redisTemplate.opsForValue()
                .getAndDelete(TICKET_PREFIX + ticket)
                .flatMap(json -> Mono.fromCallable(
                        () -> objectMapper.readValue(
                                json,
                                WebSocketTicketPayload.class
                        )
                ))
                .onErrorResume(error -> Mono.empty());
    }

    public record WebSocketTicketPayload(
            String userId,
            String email,
            String role
    ) {}
}
