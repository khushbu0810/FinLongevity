
package com.example.customer_service.chat_system.service;

import com.example.customer_service.chat_system.events.ChatInboxEvent;
import com.example.customer_service.chat_system.dto.ChatMessageReceiptResponse;
import com.example.customer_service.chat_system.dto.ChatMessageResponse;
import com.example.customer_service.chat_system.model.*;
import com.example.customer_service.chat_system.repository.ChatConversationRepository;
import com.example.customer_service.chat_system.repository.ChatMessageReceiptRepository;
import com.example.customer_service.chat_system.repository.ChatMessageRepository;
import com.example.customer_service.chat_system.repository.ChatParticipantRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ChatMessageService {

    private final ChatMessageRepository messageRepository;
    private final ChatParticipantRepository participantRepository;
    private final ChatConversationRepository conversationRepository;
    private final ChatMessageReceiptRepository receiptRepository;

    public ChatMessageService(
            ChatMessageRepository messageRepository,
            ChatParticipantRepository participantRepository, ChatConversationRepository conversationRepository, ChatMessageReceiptRepository receiptRepository
    ) {
        this.messageRepository = messageRepository;
        this.participantRepository = participantRepository;
        this.conversationRepository = conversationRepository;
        this.receiptRepository = receiptRepository;
    }

    @Transactional(readOnly = true)
    public Page<ChatMessageResponse> getConversationMessages(
            UUID conversationId,
            String userId,
            int page,
            int size
    ) {

        boolean isParticipant =
                participantRepository
                        .existsByConversationIdAndCustomerIdAndActiveTrue(
                                conversationId,
                                userId
                        );

        if (!isParticipant) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not an active participant in this conversation"
            );
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination parameters"
            );
        }

        return messageRepository
                .findByConversationIdOrderByCreatedAtDesc(
                        conversationId,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by(Sort.Direction.DESC, "createdAt")
                        )
                )
                .map(message -> {
                    boolean deleted = message.getDeletedAt() != null;

                    return new ChatMessageResponse(
                            message.getId(),
                            conversationId,
                            message.getSenderId(),
                            deleted ? "This message was deleted" : message.getContent(),
                            message.getMessageType(),
                            message.getCreatedAt(),
                            message.getEditedAt(),
                            deleted
                    );
                });
    }

    @Transactional
    public ChatMessageResponse sendMessage(
            UUID conversationId,
            String senderId,
            String content,
            MessageType messageType
    ) {

        boolean isParticipant =
                participantRepository
                        .existsByConversationIdAndCustomerIdAndActiveTrue(
                                conversationId,
                                senderId
                        );

        if (!isParticipant) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a participant in this conversation"
            );
        }

        if (content == null || content.isBlank() || content.length() > 5000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message content must contain 1 to 5000 characters"
            );
        }

        ChatConversation conversation = conversationRepository
                .findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Conversation not found"
                ));

        ChatMessage message = new ChatMessage(
                conversation,
                senderId,
                content.trim(),
                messageType
        );

        ChatMessage savedMessage = messageRepository.save(message);

        // Create a pending delivery receipt for every active recipient.
        List<ChatParticipant> participants =
                participantRepository.findByConversationIdAndActiveTrue(
                        conversationId
                );

        List<ChatMessageReceipt> receipts = new ArrayList<>();

        for (ChatParticipant participant : participants) {

            // Sender does not need a recipient receipt for their own message.
            if (!participant.getCustomerId().equals(senderId)) {

                receipts.add(
                        new ChatMessageReceipt(
                                savedMessage,
                                participant.getCustomerId()
                        )
                );
            }
        }

        if (!receipts.isEmpty()) {
            receiptRepository.saveAll(receipts);
        }

        conversation.updateLastMessageAt(Instant.now());

        conversationRepository.save(conversation);

        return new ChatMessageResponse(
                savedMessage.getId(),
                conversationId,
                savedMessage.getSenderId(),
                savedMessage.getContent(),
                savedMessage.getMessageType(),
                savedMessage.getCreatedAt(),
                savedMessage.getEditedAt(),
                false
        );
    }

    @Transactional(readOnly = true)
    public List<ChatInboxEvent> buildInboxEvents(ChatMessageResponse message) {

        List<ChatParticipant> participants =
                participantRepository.findByConversationIdAndActiveTrue(
                        message.conversationId()
                );

        List<ChatInboxEvent> events = new ArrayList<>();

        for (ChatParticipant participant : participants) {

            String userId = participant.getCustomerId();

            long unreadCount =
                    receiptRepository
                            .countByUserIdAndMessage_Conversation_IdAndReadAtIsNull(
                                    userId,
                                    message.conversationId()
                            );

            events.add(new ChatInboxEvent(
                    message.conversationId(),
                    message.messageId(),
                    userId,
                    message.senderId(),
                    message.content(),
                    message.messageType(),
                    message.createdAt(),
                    unreadCount
            ));
        }

        return events;
    }

    @Transactional
    public ChatMessageReceiptResponse markMessageDelivered(
            UUID messageId,
            String userId
    ) {
        ChatMessageReceipt receipt = receiptRepository
                .findByMessageIdAndUserId(messageId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "No delivery receipt found for this user"
                ));

        receipt.markDelivered();

        ChatMessageReceipt saved = receiptRepository.save(receipt);

        return new ChatMessageReceiptResponse(
                saved.getMessage().getId(),
                saved.getUserId(),
                saved.getDeliveredAt(),
                saved.getReadAt()
        );
    }

    @Transactional(readOnly = true)
    public ChatMessageReceipt getReceipt(UUID messageId, String userId) {
        return receiptRepository.findByMessageIdAndUserId(messageId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Delivery receipt not found"
                ));
    }

    @Transactional
    public List<ChatMessageReceiptResponse> markConversationMessagesAsRead(
            UUID conversationId,
            String userId) {

        // Verify that the user is an active participant
        boolean isParticipant =
                participantRepository.existsByConversationIdAndCustomerIdAndActiveTrue(
                        conversationId, userId
                );

        if (!isParticipant) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a participant in this conversation"
            );
        }

        // Fetch unread receipts for this user in this conversation
        List<ChatMessageReceipt> unreadReceipts =
                receiptRepository
                        .findByUserIdAndMessage_Conversation_IdAndReadAtIsNull(
                                userId, conversationId
                        );

        // Mark them as read
        unreadReceipts.forEach(ChatMessageReceipt::markRead);

        // Save and convert to response DTOs
        return receiptRepository.saveAll(unreadReceipts)
                .stream()
                .map(receipt -> new ChatMessageReceiptResponse(
                        receipt.getMessage().getId(),
                        receipt.getUserId(),
                        receipt.getDeliveredAt(),
                        receipt.getReadAt()
                ))
                .toList();
    }

    @Transactional
    public ChatMessageResponse editMessage(
            UUID messageId,
            String userId,
            String newContent
    ) {
        ChatMessage message = getMessageForModification(messageId, userId);

        if (message.getDeletedAt() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Deleted messages cannot be edited"
            );
        }

        if (newContent == null || newContent.isBlank()
                || newContent.length() > 5000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message content must contain 1 to 5000 characters"
            );
        }

        message.editContent(newContent.trim());

        ChatMessage saved = messageRepository.save(message);

        return new ChatMessageResponse(
                saved.getId(),
                saved.getConversation().getId(),
                saved.getSenderId(),
                saved.getContent(),
                saved.getMessageType(),
                saved.getCreatedAt(),
                saved.getEditedAt(),
                false
        );
    }

    @Transactional
    public ChatMessageResponse deleteMessage(
            UUID messageId,
            String userId
    ) {
        ChatMessage message = getMessageForModification(messageId, userId);

        if (message.getDeletedAt() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Message is already deleted"
            );
        }

        message.softDelete();

        ChatMessage saved = messageRepository.save(message);

        return new ChatMessageResponse(
                saved.getId(),
                saved.getConversation().getId(),
                saved.getSenderId(),
                "This message was deleted",
                saved.getMessageType(),
                saved.getCreatedAt(),
                saved.getEditedAt(),
                true
        );
    }

    private ChatMessage getMessageForModification(
            UUID messageId,
            String userId
    ) {
        ChatMessage message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Message not found"
                ));

        UUID conversationId = message.getConversation().getId();

        boolean isParticipant =
                participantRepository
                        .existsByConversationIdAndCustomerIdAndActiveTrue(
                                conversationId,
                                userId
                        );

        if (!isParticipant) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not an active participant in this conversation"
            );
        }

        if (!message.getSenderId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only modify your own messages"
            );
        }

        return message;
    }

    @Transactional(readOnly = true)
    public void validateActiveParticipant(
            UUID conversationId,
            String userId
    ) {
        boolean isParticipant =
                participantRepository
                        .existsByConversationIdAndCustomerIdAndActiveTrue(
                                conversationId,
                                userId
                        );

        if (!isParticipant) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not an active participant in this conversation"
            );
        }
    }
}
