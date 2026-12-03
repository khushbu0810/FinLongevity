
package com.example.customer_service.chat_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor
@Table(
    name = "chat_participants",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_chat_conversation_participant",
            columnNames = {"conversation_id", "customer_id"}
        )
    },
    indexes = {
        @Index(name = "idx_chat_participant_customer", columnList = "customer_id"),
        @Index(name = "idx_chat_participant_conversation", columnList = "conversation_id")
    }
)
public class ChatParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ChatConversation conversation;

    @Column(name = "customer_id", nullable = false, length = 100)
    private String customerId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "last_read_at")
    private Instant lastReadAt;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "participant_role", nullable = false, length = 20)
    private ChatParticipantRole role = ChatParticipantRole.MEMBER;

    public ChatParticipant(ChatConversation conversation, String customerId) {
        this(conversation, customerId, ChatParticipantRole.MEMBER);
    }

    public ChatParticipant(ChatConversation conversation, String customerId, ChatParticipantRole role) {
        this.conversation = conversation;
        this.customerId = customerId;
        this.role = role;
    }

    public void promoteToAdmin() {
        this.role = ChatParticipantRole.ADMIN;
    }

    public void demoteToMember() {
        this.role = ChatParticipantRole.MEMBER;
    }

    @PrePersist
    protected void onCreate() {
        this.joinedAt = Instant.now();
    }

    public void markAsRead() {
        this.lastReadAt = Instant.now();
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }
}
