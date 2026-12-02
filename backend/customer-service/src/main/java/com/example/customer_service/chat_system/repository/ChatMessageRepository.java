
package com.example.customer_service.chat_system.repository;

import com.example.customer_service.chat_system.model.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, UUID> {

    Page<ChatMessage> findByConversationIdAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID conversationId,
            Pageable pageable
    );


}
