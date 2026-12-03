package com.example.customer_service.chat_system.controller;

import com.example.customer_service.chat_system.dto.*;
import com.example.customer_service.chat_system.model.ConversationType;
import com.example.customer_service.chat_system.service.ChatConversationService;
import com.example.customer_service.chat_system.service.ChatMessageService;
import com.example.customer_service.config.GatewayUserPrincipal;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/customers/chat/conversations")
public class ChatConversationController {

    private final ChatConversationService conversationService;
    private final ChatMessageService messageService;

    public ChatConversationController(
            ChatConversationService conversationService, ChatMessageService messageService
    ) {
        this.conversationService = conversationService;
        this.messageService = messageService;
    }

    @PostMapping("/direct")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatConversationResponse createDirectConversation(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @Valid @RequestBody DirectConversationRequest request
    ) {

        if (principal == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        UUID conversationId =
                conversationService.createDirectConversation(
                        principal.userId(),
                        request.recipientUserId()
                );

        return new ChatConversationResponse(
                conversationId,
                ConversationType.DIRECT
        );
    }

    @GetMapping
    public List<ChatConversationListResponse> getMyConversations(
            @AuthenticationPrincipal GatewayUserPrincipal principal
    ) {
        if (principal == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        return conversationService.getMyConversations(principal.userId());
    }


    @GetMapping("/{conversationId}/messages")
    public Page<ChatMessageResponse> getMessages(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        return messageService.getConversationMessages(
                conversationId,
                principal.userId(),
                page,
                size
        );
    }

    @PostMapping("/group")
    public ResponseEntity<ChatConversationResponse> createGroupConversation(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @Valid @RequestBody CreateGroupConversationRequest request
    ) {
        ChatConversationResponse response =
                conversationService.createGroupConversation(
                        principal.userId(),
                        request.title(),
                        request.memberUserIds()
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    /* ================= GROUP MANAGEMENT APIs ================= */

    // Add members to a group.
    @PostMapping("/{conversationId}/members")
    public ResponseEntity<Void> addGroupMembers(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId,
            @Valid @RequestBody AddGroupMembersRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        conversationService.addGroupMembers(
                conversationId,
                principal.userId(),
                request.memberUserIds()
        );

        return ResponseEntity.noContent().build();
    }


    // Remove a member from a group.
    @DeleteMapping("/{conversationId}/members/{userId}")
    public ResponseEntity<Void> removeGroupMember(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId,
            @PathVariable String userId
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        conversationService.removeGroupMember(
                conversationId,
                principal.userId(),
                userId
        );

        return ResponseEntity.noContent().build();
    }


    // Leave a group.
    @PostMapping("/{conversationId}/leave")
    public ResponseEntity<Void> leaveGroup(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        conversationService.leaveGroup(
                conversationId,
                principal.userId()
        );

        return ResponseEntity.noContent().build();
    }


    // Rename a group.
    @PatchMapping("/{conversationId}/title")
    public ResponseEntity<Void> renameGroup(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId,
            @Valid @RequestBody RenameGroupRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        conversationService.renameGroup(
                conversationId,
                principal.userId(),
                request.title()
        );

        return ResponseEntity.noContent().build();
    }


    // Promote a group member to ADMIN.
    @PostMapping("/{conversationId}/members/{userId}/promote")
    public ResponseEntity<Void> promoteMember(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId,
            @PathVariable String userId
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        conversationService.promoteMemberToAdmin(
                conversationId,
                principal.userId(),
                userId
        );

        return ResponseEntity.noContent().build();
    }


    // Demote an ADMIN to MEMBER.
    @PostMapping("/{conversationId}/members/{userId}/demote")
    public ResponseEntity<Void> demoteMember(
            @AuthenticationPrincipal GatewayUserPrincipal principal,
            @PathVariable UUID conversationId,
            @PathVariable String userId
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            );
        }

        conversationService.demoteAdminToMember(
                conversationId,
                principal.userId(),
                userId
        );

        return ResponseEntity.noContent().build();
    }



    @GetMapping("/{conversationId}/members")
    public ResponseEntity<List<ChatGroupMemberResponse>> getGroupMembers(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal GatewayUserPrincipal principal
    ) {
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return ResponseEntity.ok(
                conversationService.getGroupMembers(
                        conversationId,
                        principal.userId()
                )
        );
    }
}