package com.example.customer_service.chat_system.controller;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
public class ChatTestController {

    private final SimpMessagingTemplate messagingTemplate;

    public ChatTestController(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat-test")
    public void receiveTestMessage(@Payload String message) {
        messagingTemplate.convertAndSend(
                "/topic/chat-test",
                "Server received: " + message
        );
    }
}