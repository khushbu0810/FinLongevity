
package com.example.customer_service.chat_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "chat_conversations")
public class ChatConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "conversation_type", nullable = false, length = 20)
    private ConversationType conversationType;

    @Column(length = 150)
    private String title;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    public ChatConversation(ConversationType conversationType, String title) {
        this.conversationType = conversationType;
        this.title = title;
    }

    @Column(name = "direct_pair_key", unique = true, length = 201)
    private String directPairKey;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public ChatConversation(
            ConversationType conversationType,
            String title,
            String directPairKey
    ) {
        this.conversationType = conversationType;
        this.title = title;
        this.directPairKey = directPairKey;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void updateLastMessageAt(Instant timestamp) {
        this.lastMessageAt = timestamp;
    }

    public void updateTitle(String title) {
        this.title = title;
    }
}
