
package com.example.customer_service.chat_system.config;

import com.example.customer_service.chat_system.repository.ChatParticipantRepository;
import com.example.customer_service.config.GatewayUserPrincipal;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ChatSubscriptionAuthorizationInterceptor
        implements ChannelInterceptor {

    private static final Pattern CONVERSATION_DESTINATION =
            Pattern.compile(
                    "^/topic/conversations/([0-9a-fA-F-]{36})(?:/(receipts|typing))?$"
            );

    private final ChatParticipantRepository participantRepository;

    public ChatSubscriptionAuthorizationInterceptor(
            ChatParticipantRepository participantRepository) {
        this.participantRepository = participantRepository;
    }

    @Override
    public Message<?> preSend(
            Message<?> message,
            MessageChannel channel) {

        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(
                        message, StompHeaderAccessor.class);

        if (accessor == null) {
            return message;
        }

        // We only authorize SUBSCRIBE requests here.
        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {

            String destination = accessor.getDestination();

            if (destination != null &&
                    destination.startsWith("/topic/conversations/")) {

                authorizeConversationSubscription(accessor, destination);
            }
        }

        return message;
    }

    private void authorizeConversationSubscription(
            StompHeaderAccessor accessor,
            String destination) {

        Principal principal = accessor.getUser();

        if (!(principal instanceof GatewayUserPrincipal user)) {
            throw new AccessDeniedException(
                    "Authenticated user not found");
        }

        Matcher matcher = CONVERSATION_DESTINATION.matcher(destination);

        if (!matcher.matches()) {
            throw new AccessDeniedException(
                    "Invalid conversation destination");
        }

        UUID conversationId;

        try {
            conversationId = UUID.fromString(matcher.group(1));
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException(
                    "Invalid conversation ID");
        }

        boolean isParticipant =
                participantRepository
                        .existsByConversationIdAndCustomerIdAndActiveTrue(
                                conversationId,
                                user.userId()
                        );

        if (!isParticipant) {
            throw new AccessDeniedException(
                    "You are not authorized to subscribe to this conversation");
        }
    }
}
