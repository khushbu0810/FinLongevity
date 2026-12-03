
package com.example.customer_service.chat_system.service;

import com.example.customer_service.chat_system.dto.ChatConversationListResponse;
import com.example.customer_service.chat_system.dto.ChatConversationResponse;
import com.example.customer_service.chat_system.model.*;
import com.example.customer_service.chat_system.repository.ChatConversationRepository;
import com.example.customer_service.chat_system.repository.ChatMessageReceiptRepository;
import com.example.customer_service.chat_system.repository.ChatMessageRepository;
import com.example.customer_service.chat_system.repository.ChatParticipantRepository;
import com.example.customer_service.repository.CustomerProfileRepository;
import com.example.customer_service.model.CustomerProfile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ChatConversationService {

    private final ChatConversationRepository conversationRepository;
    private final ChatParticipantRepository participantRepository;
    private final ChatMessageReceiptRepository receiptRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatPresenceService chatPresenceService;

    public ChatConversationService(
            ChatConversationRepository conversationRepository,
            ChatParticipantRepository participantRepository,
            ChatMessageReceiptRepository receiptRepository,
            CustomerProfileRepository customerProfileRepository,
            ChatMessageRepository chatMessageRepository, ChatPresenceService chatPresenceService
    ) {
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.receiptRepository = receiptRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.chatPresenceService = chatPresenceService;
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

        // 1. Fetch conversations in which the current user is an active participant.
        List<ChatParticipant> myParticipants =
                participantRepository.findByCustomerIdAndActiveTrue(userId);

        // 2. Extract and sort conversations by latest activity.
        List<ChatConversation> conversations = myParticipants.stream()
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
                .toList();

        // 3. Collect the other participants' identity IDs.
        Set<String> otherUserIds = conversations.stream()
                .filter(c -> c.getConversationType() == ConversationType.DIRECT)
                .flatMap(conversation ->
                        participantRepository
                                .findByConversationIdAndActiveTrue(conversation.getId())
                                .stream()
                                .map(ChatParticipant::getCustomerId)
                )
                .filter(id -> !id.equals(userId))
                .collect(Collectors.toSet());

        // 4. Fetch all other participants' profiles.
        Map<String, CustomerProfile> profilesByIdentityUserId =
                otherUserIds.isEmpty()
                        ? Map.of()
                        : customerProfileRepository
                        .findAllByIdentityUserIdIn(otherUserIds)
                        .stream()
                        .collect(Collectors.toMap(
                                CustomerProfile::getIdentityUserId,
                                Function.identity()
                        ));

        // 5. Fetch the latest messages for all conversations.
        Set<UUID> conversationIds = conversations.stream()
                .map(ChatConversation::getId)
                .collect(Collectors.toSet());

        Map<UUID, ChatMessage> latestMessagesByConversationId =
                conversationIds.isEmpty()
                        ? Map.of()
                        : chatMessageRepository
                        .findLatestMessagesByConversationIds(conversationIds)
                        .stream()
                        .collect(Collectors.toMap(
                                message -> message.getConversation().getId(),
                                Function.identity(),
                                (first, second) -> first
                        ));

        // 6. Build the conversation list response.
        return conversations.stream()
                .map(conversation -> {

                    String participantUserId = null;
                    String participantName = null;

                    // Get the other participant's details for direct conversations.
                    if (conversation.getConversationType() == ConversationType.DIRECT) {

                        participantUserId =
                                participantRepository
                                        .findByConversationIdAndActiveTrue(conversation.getId())
                                        .stream()
                                        .map(ChatParticipant::getCustomerId)
                                        .filter(id -> !id.equals(userId))
                                        .findFirst()
                                        .orElse(null);

                        CustomerProfile otherProfile =
                                participantUserId != null
                                        ? profilesByIdentityUserId.get(participantUserId)
                                        : null;

                        if (otherProfile != null) {
                            participantName =
                                    otherProfile.getFirstName() + " "
                                            + otherProfile.getLastName();
                        }
                    }

                    boolean participantOnline =
                            participantUserId != null
                                    && chatPresenceService.isOnline(participantUserId);

                    int memberCount = 0;
                    int onlineMemberCount = 0;

                    if (conversation.getConversationType() == ConversationType.GROUP) {

                        List<ChatParticipant> groupParticipants =
                                participantRepository.findByConversationIdAndActiveTrue(
                                        conversation.getId()
                                );

                        memberCount = groupParticipants.size();

                        onlineMemberCount = (int) groupParticipants.stream()
                                .filter(participant ->
                                        chatPresenceService.isOnline(participant.getCustomerId())
                                )
                                .count();

                    } else {

                        memberCount = 2;
                        onlineMemberCount = participantOnline ? 1 : 0;
                    }

                    // Get the latest message preview.
                    ChatMessage latestMessage =
                            latestMessagesByConversationId.get(conversation.getId());

                    String lastMessagePreview =
                            latestMessage != null
                                    ? latestMessage.getContent()
                                    : null;

                    // Get unread message count.
                    long unreadCount =
                            receiptRepository
                                    .countByUserIdAndMessage_Conversation_IdAndReadAtIsNull(
                                            userId,
                                            conversation.getId()
                                    );

                    return new ChatConversationListResponse(
                            conversation.getId(),
                            conversation.getConversationType(),
                            conversation.getTitle(),
                            participantUserId,
                            participantName,
                            participantOnline,
                            conversation.getCreatedAt(),
                            conversation.getLastMessageAt(),
                            lastMessagePreview,
                            unreadCount,
                            memberCount,
                            onlineMemberCount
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

    @Transactional
    public ChatConversationResponse createGroupConversation(
            String creatorUserId,
            String title,
            List<String> memberUserIds
    ) {
        if (creatorUserId == null || creatorUserId.isBlank()) {
            throw new IllegalArgumentException("Creator user ID is required");
        }

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Group name is required");
        }

        if (memberUserIds == null || memberUserIds.isEmpty()) {
            throw new IllegalArgumentException("At least one member is required");
        }

        // Remove duplicate IDs and include the creator.
        Set<String> allMemberIds = new LinkedHashSet<>();
        allMemberIds.add(creatorUserId);

        for (String memberId : memberUserIds) {
            if (memberId == null || memberId.isBlank()) {
                throw new IllegalArgumentException("Member user ID cannot be blank");
            }

            allMemberIds.add(memberId.trim());
        }

        // A group must contain at least two unique users.
        if (allMemberIds.size() < 2) {
            throw new IllegalArgumentException(
                    "A group must have at least two members"
            );
        }

        // Validate that every requested user has a customer profile.
        List<CustomerProfile> profiles =
                customerProfileRepository.findAllByIdentityUserIdIn(allMemberIds);

        Set<String> existingUserIds = profiles.stream()
                .map(CustomerProfile::getIdentityUserId)
                .collect(Collectors.toSet());

        if (!existingUserIds.containsAll(allMemberIds)) {
            throw new IllegalArgumentException(
                    "One or more group members do not exist"
            );
        }

        // Create group conversation.
        ChatConversation conversation = new ChatConversation(
                ConversationType.GROUP,
                title.trim()
        );

        conversation = conversationRepository.save(conversation);

        // Add participants and assign roles.
        List<ChatParticipant> participants = new ArrayList<>();

        for (String memberId : allMemberIds) {

            ChatParticipantRole role = memberId.equals(creatorUserId)
                    ? ChatParticipantRole.ADMIN
                    : ChatParticipantRole.MEMBER;

            participants.add(new ChatParticipant(
                    conversation,
                    memberId,
                    role
            ));
        }
        participantRepository.saveAll(participants);


        return new ChatConversationResponse(
                conversation.getId(),
                conversation.getConversationType()
        );
    }
}
