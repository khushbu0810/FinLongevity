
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
    name = "chat_messages",
    indexes = {
        @Index(
            name = "idx_chat_message_conversation_created",
            columnList = "conversation_id, created_at"
        ),
        @Index(
            name = "idx_chat_message_sender",
            columnList = "sender_id"
        )
    }
)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ChatConversation conversation;

    @Column(name = "sender_id", nullable = false, length = 100)
    private String senderId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 20)
    private MessageType messageType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "edited_at")
    private Instant editedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    public ChatMessage(
            ChatConversation conversation,
            String senderId,
            String content,
            MessageType messageType
    ) {
        this.conversation = conversation;
        this.senderId = senderId;
        this.content = content;
        this.messageType = messageType;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public void editContent(String content) {
        this.content = content;
        this.editedAt = Instant.now();
    }

    public void softDelete() {
        this.deletedAt = Instant.now();
    }
}
