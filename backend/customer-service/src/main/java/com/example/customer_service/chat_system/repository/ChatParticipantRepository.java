
package com.example.customer_service.chat_system.repository;

import com.example.customer_service.chat_system.model.ChatParticipant;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatParticipantRepository
        extends JpaRepository<ChatParticipant, UUID> {

    List<ChatParticipant> findByConversationIdAndActiveTrue(
            UUID conversationId
    );

    Optional<ChatParticipant> findByConversationIdAndCustomerId(
            UUID conversationId,
            String customerId
    );

    boolean existsByConversationIdAndCustomerIdAndActiveTrue(
            UUID conversationId,
            String customerId
    );

    @EntityGraph(attributePaths = "conversation")
    List<ChatParticipant> findByCustomerIdAndActiveTrue(
            String customerId
    );

    // Find all active members of a group.
    List<ChatParticipant> findByConversationIdAndActiveTrueOrderByJoinedAtAsc(
            UUID conversationId
    );

    // Count active members.
    long countByConversationIdAndActiveTrue(
            UUID conversationId
    );

    // Find active administrators.
    List<ChatParticipant> findByConversationIdAndActiveTrueAndRole(
            UUID conversationId,
            com.example.customer_service.chat_system.model.ChatParticipantRole role
    );

    // Check whether a user is an active administrator.
    boolean existsByConversationIdAndCustomerIdAndActiveTrueAndRole(
            UUID conversationId,
            String customerId,
            com.example.customer_service.chat_system.model.ChatParticipantRole role
    );
}
