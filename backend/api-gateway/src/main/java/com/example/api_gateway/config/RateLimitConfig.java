
package com.example.api_gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

@Configuration
public class RateLimitConfig {

    /**
     * uses the authenticated user ID inserted by your existing JWT filter.
     */
    @Bean
    @Primary
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest()
                    .getHeaders()
                    .getFirst("X-Authenticated-User-Id");

            if (userId != null && !userId.isBlank()) {
                return Mono.just("user:" + userId);
            }

            // Fallback for public endpoints that share a general route.
            return resolveClientIp(exchange)
                    .map(ip -> "ip:" + ip);
        };
    }

    /**
     * uses the actual remote client IP for public login and registration requests.
     */
    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> resolveClientIp(exchange)
                .map(ip -> "ip:" + ip);
    }

    private Mono<String> resolveClientIp(ServerWebExchange exchange) {
        InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
        if (remoteAddress == null) {
            return Mono.just("unknown");
        }
        if (remoteAddress.getAddress() != null) {
            return Mono.just(remoteAddress.getAddress().getHostAddress()
            );
        }
        return Mono.just(remoteAddress.getHostString());
    }
}
