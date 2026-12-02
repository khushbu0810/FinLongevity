package com.example.customer_service.chat_system.controller;

import com.example.customer_service.chat_system.dto.ChatInboxEvent;
import com.example.customer_service.chat_system.dto.ChatMessageReceiptResponse;
import com.example.customer_service.chat_system.dto.ChatMessageResponse;
import com.example.customer_service.chat_system.dto.SendChatMessageRequest;
import com.example.customer_service.chat_system.model.ChatMessageReceipt;
import com.example.customer_service.chat_system.service.ChatMessageService;
import com.example.customer_service.config.GatewayUserPrincipal;

import jakarta.validation.Valid;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@Controller
public class ChatMessagingController {

    private final ChatMessageService messageService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatMessagingController(
            ChatMessageService messageService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.messageService = messageService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat/{conversationId}/send")
    public void sendMessage(
            @DestinationVariable UUID conversationId,
            @Payload @Valid SendChatMessageRequest request,
            Principal principal
    ) {

        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new IllegalStateException(
                    "Authenticated WebSocket user not found"
            );
        }

        ChatMessageResponse response = messageService.sendMessage(
                conversationId,
                user.userId(),
                request.content(),
                request.messageType()
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId,
                response
        );

        // Send private inbox updates to all active conversation participants.
        List<ChatInboxEvent> inboxEvents =
                messageService.buildInboxEvents(response);

        for (ChatInboxEvent event : inboxEvents) {

            messagingTemplate.convertAndSendToUser(
                    event.recipientUserId(),
                    "/queue/chat/inbox",
                    event
            );
        }
    }

    @MessageMapping("/chat/messages/{messageId}/delivered")
    public void markDelivered(
            @DestinationVariable UUID messageId,
            Principal principal
    ) {
        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new IllegalStateException(
                    "Authenticated WebSocket user not found"
            );
        }

        ChatMessageReceiptResponse response =
                messageService.markMessageDelivered(
                        messageId,
                        user.userId()
                );

        // Notify conversation participants that delivery was confirmed.
        ChatMessageReceipt receipt = messageService.getReceipt(messageId, user.userId());

        messagingTemplate.convertAndSend(
                "/topic/conversations/" +
                        receipt.getMessage().getConversation().getId() +
                        "/receipts",
                response
        );
    }

    @MessageMapping("/chat/{conversationId}/read")
    public void markConversationAsRead(
            @DestinationVariable UUID conversationId,
            Principal principal) {

        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new AccessDeniedException("Unauthenticated WebSocket user");
        }

        List<ChatMessageReceiptResponse> receipts =
                messageService.markConversationMessagesAsRead(
                        conversationId,
                        user.userId()
                );

        if (!receipts.isEmpty()) {
            messagingTemplate.convertAndSend(
                    "/topic/conversations/" + conversationId + "/receipts",
                    receipts
            );
        }
    }
}