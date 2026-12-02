
package com.example.customer_service.chat_system.service;

import com.example.customer_service.chat_system.dto.ChatConversationListResponse;
import com.example.customer_service.chat_system.model.ChatConversation;
import com.example.customer_service.chat_system.model.ChatParticipant;
import com.example.customer_service.chat_system.model.ConversationType;
import com.example.customer_service.chat_system.repository.ChatConversationRepository;
import com.example.customer_service.chat_system.repository.ChatMessageReceiptRepository;
import com.example.customer_service.chat_system.repository.ChatMessageRepository;
import com.example.customer_service.chat_system.repository.ChatParticipantRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ChatConversationService {

    private final ChatConversationRepository conversationRepository;
    private final ChatParticipantRepository participantRepository;
    private final ChatMessageReceiptRepository messageRepository;

    public ChatConversationService(
            ChatConversationRepository conversationRepository,
            ChatParticipantRepository participantRepository,
            ChatMessageReceiptRepository messageRepository
    ) {
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.messageRepository = messageRepository;
    }

    @Transactional
    public UUID createDirectConversation(
            String firstUserId,
            String secondUserId
    ) {

        if (firstUserId == null || secondUserId == null
                || firstUserId.isBlank() || secondUserId.isBlank()) {
            throw new IllegalArgumentException("User IDs are required");
        }

        if (firstUserId.equals(secondUserId)) {
            throw new IllegalArgumentException(
                    "Cannot create a conversation with yourself"
            );
        }

        String directPairKey = createPairKey(firstUserId, secondUserId);

        var existingConversation =
                conversationRepository.findByDirectPairKeyAndConversationType(
                        directPairKey,
                        ConversationType.DIRECT
                );

        if (existingConversation.isPresent()) {
            return existingConversation.get().getId();
        }

        ChatConversation conversation = new ChatConversation(
                ConversationType.DIRECT,
                null,
                directPairKey
        );

        conversation = conversationRepository.save(conversation);

        participantRepository.saveAll(List.of(
                new ChatParticipant(conversation, firstUserId),
                new ChatParticipant(conversation, secondUserId)
        ));

        return conversation.getId();
    }

    @Transactional(readOnly = true)
    public List<ChatConversationListResponse> getMyConversations(
            String userId
    ) {

        return participantRepository
                .findByCustomerIdAndActiveTrue(userId)
                .stream()
                .map(ChatParticipant::getConversation)
                .distinct()
                .sorted(
                        Comparator.comparing(
                                (ChatConversation conversation) ->
                                        conversation.getLastMessageAt() != null
                                                ? conversation.getLastMessageAt()
                                                : conversation.getCreatedAt()
                        ).reversed()
                )
                .map(conversation -> {

                    long unreadCount =
                            messageRepository
                                    .countByUserIdAndMessage_Conversation_IdAndReadAtIsNull(
                                            userId,
                                            conversation.getId()
                                    );

                    return new ChatConversationListResponse(
                            conversation.getId(),
                            conversation.getConversationType(),
                            conversation.getTitle(),
                            conversation.getCreatedAt(),
                            conversation.getLastMessageAt(),
                            unreadCount
                    );
                })
                .toList();
    }

    private String createPairKey(
            String firstUserId,
            String secondUserId
    ) {
        return firstUserId.compareTo(secondUserId) < 0
                ? firstUserId + ":" + secondUserId
                : secondUserId + ":" + firstUserId;
    }
}
