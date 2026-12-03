
package com.example.customer_service.chat_system.service;

import com.example.customer_service.chat_system.events.ChatPresenceEvent;
import com.example.customer_service.chat_system.model.ChatParticipant;
import com.example.customer_service.chat_system.repository.ChatParticipantRepository;
import com.example.customer_service.config.GatewayUserPrincipal;

import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ChatPresenceService {

    private static final String SESSION_PREFIX =
            "finlongevity:chat:presence:user:";

    private static final String SESSION_USER_PREFIX =
            "finlongevity:chat:presence:session:";

    private final StringRedisTemplate redisTemplate;
    private final ChatParticipantRepository participantRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private static final DefaultRedisScript<Long> ADD_SESSION_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local added = redis.call('SADD', KEYS[1], ARGV[1])
                    local count = redis.call('SCARD', KEYS[1])

                    if added == 1 and count == 1 then
                        return 1
                    end

                    return 0
                    """,
                    Long.class
            );

    private static final DefaultRedisScript<Long> REMOVE_SESSION_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local removed = redis.call('SREM', KEYS[1], ARGV[1])
                    local count = redis.call('SCARD', KEYS[1])

                    if removed == 1 and count == 0 then
                        redis.call('DEL', KEYS[1])
                        return 1
                    end

                    return 0
                    """,
                    Long.class
            );

    public ChatPresenceService(
            StringRedisTemplate redisTemplate,
            ChatParticipantRepository participantRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.redisTemplate = redisTemplate;
        this.participantRepository = participantRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {

        StompHeaderAccessor accessor =
                StompHeaderAccessor.wrap(event.getMessage());

        if (!(accessor.getUser() instanceof GatewayUserPrincipal user)) {
            return;
        }

        String userId = user.userId();
        String sessionId = accessor.getSessionId();

        if (sessionId == null) {
            return;
        }

        String userSessionsKey = SESSION_PREFIX + userId;
        String sessionUserKey = SESSION_USER_PREFIX + sessionId;

        // Store the session-to-user mapping for disconnect handling.
        redisTemplate.opsForValue().set(
                sessionUserKey,
                userId,
                Duration.ofHours(24)
        );

        Long result = redisTemplate.execute(
                ADD_SESSION_SCRIPT,
                List.of(userSessionsKey),
                sessionId
        );

        // Notify only when the user's first session connects.
        if (Long.valueOf(1L).equals(result)) {
            broadcastPresence(userId, true);
        }
    }

    @EventListener
    public void handleSessionDisconnected(SessionDisconnectEvent event) {

        String sessionId = event.getSessionId();

        if (sessionId == null) {
            return;
        }

        String sessionUserKey = SESSION_USER_PREFIX + sessionId;

        String userId = redisTemplate.opsForValue().get(sessionUserKey);

        if (userId == null &&
                event.getUser() instanceof GatewayUserPrincipal user) {
            userId = user.userId();
        }

        redisTemplate.delete(sessionUserKey);

        if (userId == null) {
            return;
        }

        String userSessionsKey = SESSION_PREFIX + userId;

        Long result = redisTemplate.execute(
                REMOVE_SESSION_SCRIPT,
                List.of(userSessionsKey),
                sessionId
        );

        // Notify only when the user's last session disconnects.
        if (Long.valueOf(1L).equals(result)) {
            broadcastPresence(userId, false);
        }
    }

    public boolean isOnline(String userId) {

        Long activeSessions = redisTemplate
                .opsForSet()
                .size(SESSION_PREFIX + userId);

        return activeSessions != null && activeSessions > 0;
    }

    private void broadcastPresence(String changedUserId, boolean online) {

        Set<String> recipientIds = new HashSet<>();

        // Find all active conversations of the user.
        List<ChatParticipant> conversations =
                participantRepository.findByCustomerIdAndActiveTrue(
                        changedUserId
                );

        for (ChatParticipant participant : conversations) {

            UUID conversationId = participant.getConversation().getId();

            List<ChatParticipant> participants =
                    participantRepository.findByConversationIdAndActiveTrue(
                            conversationId
                    );

            for (ChatParticipant other : participants) {

                if (!other.getCustomerId().equals(changedUserId)) {
                    recipientIds.add(other.getCustomerId());
                }
            }
        }

        ChatPresenceEvent presenceEvent = new ChatPresenceEvent(
                changedUserId,
                online,
                Instant.now()
        );

        // Send a private presence event to each conversation participant.
        for (String recipientId : recipientIds) {

            messagingTemplate.convertAndSendToUser(
                    recipientId,
                    "/queue/chat/presence",
                    presenceEvent
            );
        }
    }
}
