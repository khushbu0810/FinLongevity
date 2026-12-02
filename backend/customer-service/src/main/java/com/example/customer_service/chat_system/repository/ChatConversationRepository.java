
package com.example.customer_service.chat_system.repository;

import com.example.customer_service.chat_system.model.ChatConversation;
import com.example.customer_service.chat_system.model.ConversationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ChatConversationRepository
        extends JpaRepository<ChatConversation, UUID> {
    Optional<ChatConversation> findByDirectPairKeyAndConversationType(
            String directPairKey,
            ConversationType conversationType
    );
}
