package com.example.customer_service.chat_system.controller;

import com.example.customer_service.chat_system.dto.*;
import com.example.customer_service.chat_system.events.ChatInboxEvent;
import com.example.customer_service.chat_system.events.ChatTypingEvent;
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

    @MessageMapping("/chat/messages/{messageId}/edit")
    public void editMessage(
            @DestinationVariable UUID messageId,
            @Payload @Valid EditChatMessageRequest request,
            Principal principal
    ) {
        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new IllegalStateException(
                    "Authenticated WebSocket user not found"
            );
        }

        ChatMessageResponse response = messageService.editMessage(
                messageId,
                user.userId(),
                request.content()
        );

        // Notify everyone in the conversation.
        messagingTemplate.convertAndSend(
                "/topic/conversations/" + response.conversationId(),
                response
        );

        // Update participants' inbox previews.
        sendInboxUpdates(response);
    }

    @MessageMapping("/chat/messages/{messageId}/delete")
    public void deleteMessage(
            @DestinationVariable UUID messageId,
            Principal principal
    ) {
        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new IllegalStateException(
                    "Authenticated WebSocket user not found"
            );
        }

        ChatMessageResponse response = messageService.deleteMessage(
                messageId,
                user.userId()
        );

        // Notify everyone in the conversation.
        messagingTemplate.convertAndSend(
                "/topic/conversations/" + response.conversationId(),
                response
        );

        // Update participants' inbox previews.
        sendInboxUpdates(response);
    }

    @MessageMapping("/chat/{conversationId}/typing")
    public void typing(
            @DestinationVariable UUID conversationId,
            @Payload ChatTypingEvent request,
            Principal principal
    ) {
        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new IllegalStateException(
                    "Authenticated WebSocket user not found"
            );
        }

        messageService.validateActiveParticipant(
                conversationId,
                user.userId()
        );

        ChatTypingEvent event = new ChatTypingEvent(
                user.userId(),
                request.typing()
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId + "/typing",
                event
        );
    }

    private void sendInboxUpdates(ChatMessageResponse response) {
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
}