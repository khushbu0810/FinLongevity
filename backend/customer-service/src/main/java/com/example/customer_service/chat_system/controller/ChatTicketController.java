
package com.example.customer_service.chat_system.controller;

import com.example.customer_service.chat_system.dto.WebSocketTicketResponse;
import com.example.customer_service.chat_system.service.ChatTicketService;
import com.example.customer_service.config.GatewayUserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers/chat")
public class ChatTicketController {

    private final ChatTicketService chatTicketService;

    public ChatTicketController(ChatTicketService chatTicketService) {
        this.chatTicketService = chatTicketService;
    }

    @PostMapping("/ticket")
    public ResponseEntity<WebSocketTicketResponse> createTicket(
            @AuthenticationPrincipal GatewayUserPrincipal principal
    ) throws JsonProcessingException {

        if (principal == null) {
            return ResponseEntity.status(401).build();
        }

        return ResponseEntity.ok(chatTicketService.createTicket(principal)
        );
    }
}
