
package com.example.identity_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OAuthLoginCodeService {

    private static final String KEY_PREFIX = "oauth:login:code:";
    private static final Duration CODE_TTL = Duration.ofSeconds(60);

    private final StringRedisTemplate redisTemplate;

    public String createLoginCode(Long userId) {
        String code = UUID.randomUUID().toString();

        redisTemplate.opsForValue().set(
                KEY_PREFIX + code,
                userId.toString(),
                CODE_TTL
        );

        return code;
    }

    public Optional<Long> consumeLoginCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }

        // Atomic GET + DELETE: a code can only be used once.
        String userId = redisTemplate.opsForValue()
                .getAndDelete(KEY_PREFIX + code);

        if (userId == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(Long.parseLong(userId));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
