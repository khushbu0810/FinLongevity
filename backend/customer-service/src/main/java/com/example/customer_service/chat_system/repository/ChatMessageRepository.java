
package com.example.customer_service.chat_system.repository;

import com.example.customer_service.chat_system.model.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, UUID> {

    Page<ChatMessage> findByConversationIdAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID conversationId,
            Pageable pageable
    );

    @Query("""
        SELECT m
        FROM ChatMessage m
        WHERE m.conversation.id IN :conversationIds
          AND m.deletedAt IS NULL
          AND m.createdAt = (
              SELECT MAX(m2.createdAt)
              FROM ChatMessage m2
              WHERE m2.conversation.id = m.conversation.id
                AND m2.deletedAt IS NULL
          )
        ORDER BY m.createdAt DESC
        """)
    List<ChatMessage> findLatestMessagesByConversationIds(
            @Param("conversationIds") Collection<UUID> conversationIds
    );

    Page<ChatMessage> findByConversationIdOrderByCreatedAtDesc(
            UUID conversationId,
            Pageable pageable
    );
}
