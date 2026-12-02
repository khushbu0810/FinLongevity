
package com.example.customer_service.chat_system.repository;

import com.example.customer_service.chat_system.model.ChatMessageReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatMessageReceiptRepository
        extends JpaRepository<ChatMessageReceipt, UUID> {

    List<ChatMessageReceipt> findByUserIdAndReadAtIsNull(
            String userId
    );

    Optional<ChatMessageReceipt> findByMessageIdAndUserId(
            UUID messageId,
            String userId
    );

    List<ChatMessageReceipt> findByMessageId(
            UUID messageId
    );

    List<ChatMessageReceipt>
    findByUserIdAndMessage_Conversation_IdAndReadAtIsNull(
            String userId,
            UUID conversationId
    );

    long countByUserIdAndMessage_Conversation_IdAndReadAtIsNull(
            String userId,
            UUID conversationId
    );
}
