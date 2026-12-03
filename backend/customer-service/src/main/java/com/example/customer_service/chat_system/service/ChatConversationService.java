
package com.example.customer_service.chat_system.service;

import com.example.customer_service.chat_system.dto.ChatConversationListResponse;
import com.example.customer_service.chat_system.dto.ChatConversationResponse;
import com.example.customer_service.chat_system.dto.ChatGroupMemberResponse;
import com.example.customer_service.chat_system.model.*;
import com.example.customer_service.chat_system.repository.ChatConversationRepository;
import com.example.customer_service.chat_system.repository.ChatMessageReceiptRepository;
import com.example.customer_service.chat_system.repository.ChatMessageRepository;
import com.example.customer_service.chat_system.repository.ChatParticipantRepository;
import com.example.customer_service.repository.CustomerProfileRepository;
import com.example.customer_service.model.CustomerProfile;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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


    /* ================= GROUP MANAGEMENT ================= */

    // Add members to a group. Only ADMIN can add members.
    @Transactional
    public void addGroupMembers(
            UUID conversationId,
            String actorUserId,
            List<String> memberUserIds
    ) {
        ChatConversation conversation =
                getGroupConversation(conversationId);

        requireGroupAdmin(conversationId, actorUserId);

        if (memberUserIds == null || memberUserIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one member ID is required"
            );
        }

        Set<String> requestedIds = memberUserIds.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(id -> !id.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (requestedIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Valid member IDs are required"
            );
        }

        // Validate that all users have customer profiles.
        Set<String> existingUserIds =
                customerProfileRepository
                        .findAllByIdentityUserIdIn(requestedIds)
                        .stream()
                        .map(CustomerProfile::getIdentityUserId)
                        .collect(Collectors.toSet());

        if (!existingUserIds.containsAll(requestedIds)) {
            throw new IllegalArgumentException(
                    "One or more users do not exist"
            );
        }

        List<ChatParticipant> participantsToSave = new ArrayList<>();

        for (String memberId : requestedIds) {

            Optional<ChatParticipant> existing =
                    participantRepository.findByConversationIdAndCustomerId(
                            conversationId,
                            memberId
                    );

            if (existing.isPresent()) {

                ChatParticipant participant = existing.get();

                if (!participant.isActive()) {
                    participant.demoteToMember();
                    participant.activate();
                    participantsToSave.add(participant);
                }

                // Already-active members are left unchanged.
                continue;
            }

            participantsToSave.add(
                    new ChatParticipant(
                            conversation,
                            memberId,
                            ChatParticipantRole.MEMBER
                    )
            );
        }

        participantRepository.saveAll(participantsToSave);
    }


    // Remove a member from a group. Only ADMIN can remove members.
    @Transactional
    public void removeGroupMember(
            UUID conversationId,
            String actorUserId,
            String memberUserId
    ) {
        getGroupConversation(conversationId);
        requireGroupAdmin(conversationId, actorUserId);

        ChatParticipant target =
                getActiveParticipant(conversationId, memberUserId);

        // Protect the last active administrator.
        if (target.getRole() == ChatParticipantRole.ADMIN) {
            ensureAnotherActiveAdminExists(conversationId, memberUserId);
        }

        target.deactivate();
        participantRepository.save(target);
    }


    // Leave a group voluntarily.
    @Transactional
    public void leaveGroup(
            UUID conversationId,
            String userId
    ) {
        getGroupConversation(conversationId);

        ChatParticipant participant =
                getActiveParticipant(conversationId, userId);

        if (participant.getRole() == ChatParticipantRole.ADMIN) {
            ensureAnotherActiveAdminExists(conversationId, userId);
        }

        participant.deactivate();
        participantRepository.save(participant);
    }


    // Rename a group. Only ADMIN can rename it.
    @Transactional
    public void renameGroup(
            UUID conversationId,
            String actorUserId,
            String newTitle
    ) {
        ChatConversation conversation =
                getGroupConversation(conversationId);

        requireGroupAdmin(conversationId, actorUserId);

        if (newTitle == null || newTitle.isBlank()) {
            throw new IllegalArgumentException(
                    "Group name cannot be empty"
            );
        }

        String cleanedTitle = newTitle.trim();

        if (cleanedTitle.length() > 100) {
            throw new IllegalArgumentException(
                    "Group name cannot exceed 100 characters"
            );
        }

        conversation.updateTitle(cleanedTitle);
        conversationRepository.save(conversation);
    }


    // Promote a member to ADMIN. Only an existing ADMIN can do this.
    @Transactional
    public void promoteMemberToAdmin(
            UUID conversationId,
            String actorUserId,
            String memberUserId
    ) {
        getGroupConversation(conversationId);
        requireGroupAdmin(conversationId, actorUserId);

        ChatParticipant target =
                getActiveParticipant(conversationId, memberUserId);

        target.promoteToAdmin();
        participantRepository.save(target);
    }


    // Demote an ADMIN to MEMBER. Only an existing ADMIN can do this.
    @Transactional
    public void demoteAdminToMember(
            UUID conversationId,
            String actorUserId,
            String memberUserId
    ) {
        getGroupConversation(conversationId);
        requireGroupAdmin(conversationId, actorUserId);

        ChatParticipant target =
                getActiveParticipant(conversationId, memberUserId);

        if (target.getRole() == ChatParticipantRole.ADMIN) {
            ensureAnotherActiveAdminExists(conversationId, memberUserId);
        }

        target.demoteToMember();
        participantRepository.save(target);
    }


    /* ================= PRIVATE VALIDATION METHODS ================= */

    // Ensure that the conversation exists and is a GROUP.
    private ChatConversation getGroupConversation(UUID conversationId) {

        ChatConversation conversation =
                conversationRepository.findById(conversationId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Conversation not found"
                                )
                        );

        if (conversation.getConversationType() != ConversationType.GROUP) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This operation is only allowed for group conversations"
            );
        }

        return conversation;
    }


    // Ensure that the caller is an active ADMIN.
    private void requireGroupAdmin(
            UUID conversationId,
            String userId
    ) {
        boolean isAdmin =
                participantRepository
                        .existsByConversationIdAndCustomerIdAndActiveTrueAndRole(
                                conversationId,
                                userId,
                                ChatParticipantRole.ADMIN
                        );

        if (!isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only group administrators can perform this operation"
            );
        }
    }


    // Retrieve an active participant.
    private ChatParticipant getActiveParticipant(
            UUID conversationId,
            String userId
    ) {
        return participantRepository
                .findByConversationIdAndCustomerId(conversationId, userId)
                .filter(ChatParticipant::isActive)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Active group member not found"
                        )
                );
    }


    // Prevent removal, departure, or demotion of the last active ADMIN.
    private void ensureAnotherActiveAdminExists(
            UUID conversationId,
            String adminUserId
    ) {
        long otherAdminCount =
                participantRepository
                        .findByConversationIdAndActiveTrueAndRole(
                                conversationId,
                                ChatParticipantRole.ADMIN
                        )
                        .stream()
                        .filter(admin ->
                                !admin.getCustomerId().equals(adminUserId)
                        )
                        .count();

        if (otherAdminCount == 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The last group administrator cannot leave, be removed, or be demoted. Promote another member first."
            );
        }
    }


    @Transactional(readOnly = true)
    public List<ChatGroupMemberResponse> getGroupMembers(
            UUID conversationId,
            String requesterUserId
    ) {
        // Validate group conversation.
        getGroupConversation(conversationId);

        // Only active participants can view group members.
        getActiveParticipant(conversationId, requesterUserId);

        // Fetch active participants.
        List<ChatParticipant> participants =
                participantRepository
                        .findByConversationIdAndActiveTrueOrderByJoinedAtAsc(
                                conversationId
                        );

        // Collect identity user IDs.
        Set<String> userIds = participants.stream()
                .map(ChatParticipant::getCustomerId)
                .collect(Collectors.toSet());

        // Fetch all customer profiles in one database query.
        Map<String, CustomerProfile> profilesByUserId =
                customerProfileRepository
                        .findAllByIdentityUserIdIn(userIds)
                        .stream()
                        .collect(Collectors.toMap(
                                CustomerProfile::getIdentityUserId,
                                Function.identity()
                        ));

        // Build response with customer names.
        return participants.stream()
                .map(participant -> {

                    String userId = participant.getCustomerId();

                    CustomerProfile profile =
                            profilesByUserId.get(userId);

                    String name = userId;

                    if (profile != null) {
                        String firstName = profile.getFirstName() != null
                                ? profile.getFirstName().trim()
                                : "";

                        String lastName = profile.getLastName() != null
                                ? profile.getLastName().trim()
                                : "";

                        String fullName = (firstName + " " + lastName).trim();

                        if (!fullName.isBlank()) {
                            name = fullName;
                        }
                    }

                    return new ChatGroupMemberResponse(
                            userId,
                            name,
                            participant.getRole(),
                            chatPresenceService.isOnline(userId),
                            participant.getJoinedAt()
                    );
                })
                .toList();
    }


}
