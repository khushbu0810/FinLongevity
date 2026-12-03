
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
    name = "chat_message_receipts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_chat_message_recipient",
            columnNames = {"message_id", "user_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_chat_receipt_user",
            columnList = "user_id"
        ),
        @Index(
            name = "idx_chat_receipt_message",
            columnList = "message_id"
        )
    }
)
public class ChatMessageReceipt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id", nullable = false)
    private ChatMessage message;

    @Column(name = "user_id", nullable = false, length = 100)
    private String userId;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    public ChatMessageReceipt(ChatMessage message, String userId) {
        this.message = message;
        this.userId = userId;
    }

    public void markDelivered() {
        if (this.deliveredAt == null) {
            this.deliveredAt = Instant.now();
        }
    }

    public void markRead() {
        if (this.deliveredAt == null) {
            this.deliveredAt = Instant.now();
        }

        if (this.readAt == null) {
            this.readAt = Instant.now();
        }
    }
}
