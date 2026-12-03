
package com.example.api_gateway.config;

import com.example.api_gateway.service.WebSocketTicketValidator;
import com.example.api_gateway.service.WebSocketTicketValidator.WebSocketTicketPayload;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.Optional;

@Component
public class JwtGatewayFilter implements GlobalFilter, Ordered {

    private static final String REGISTER_PATH = "/api/identity/auth/register";
    private static final String LOGIN_PATH = "/api/identity/auth/login";
    private static final String IDENTITY_HEALTH_PATH = "/api/identity/health";

    private static final String WEBSOCKET_PATH = "/api/customers/ws-chat";

    private static final String USER_ID_HEADER = "X-Authenticated-User-Id";
    private static final String EMAIL_HEADER = "X-Authenticated-User-Email";
    private static final String ROLE_HEADER = "X-Authenticated-User-Role";

    private final SecretKey signingKey;
    private final WebSocketTicketValidator ticketValidator;

    public JwtGatewayFilter(
            @Value("${security.jwt.secret-base64}") String secretBase64,
            WebSocketTicketValidator ticketValidator) {
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretBase64));
        this.ticketValidator = ticketValidator;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Allow CORS preflight requests.
        if (exchange.getRequest().getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }

        // Special authentication for WebSocket handshake.
        if (isWebSocketHandshake(exchange)) {
            return authenticateWebSocket(exchange, chain);
        }

        // Existing public paths and non-API paths.
        if (isPublicPath(path) || !path.startsWith("/api/")) {
            return chain.filter(exchange);
        }

        // Existing JWT authentication for normal API requests.
        String authorization = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            return unauthorized(exchange);
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String email = claims.getSubject();
            Object userIdClaim = claims.get("userId");
            Object roleClaim = claims.get("role");

            if (email == null || email.isBlank()
                    || userIdClaim == null || roleClaim == null) {
                return unauthorized(exchange);
            }

            String userId = userIdClaim.toString();
            String role = roleClaim.toString();

            ServerHttpRequest authenticatedRequest =
                    exchange.getRequest().mutate()
                            .headers(headers -> {
                                removeIdentityHeaders(headers);

                                headers.set(USER_ID_HEADER, userId);
                                headers.set(EMAIL_HEADER, email);
                                headers.set(ROLE_HEADER, role);
                            })
                            .build();

            return chain.filter(exchange.mutate()
                    .request(authenticatedRequest)
                    .build());

        } catch (JwtException | IllegalArgumentException exception) {
            return unauthorized(exchange);
        }
    }

    private boolean isWebSocketHandshake(ServerWebExchange exchange) {

        String path = exchange.getRequest().getURI().getPath();

        String upgrade = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.UPGRADE);

        return WEBSOCKET_PATH.equals(path)
                && exchange.getRequest().getMethod() == HttpMethod.GET
                && upgrade != null
                && "websocket".equalsIgnoreCase(upgrade);
    }


    private Mono<Void> authenticateWebSocket(
            ServerWebExchange exchange,
            GatewayFilterChain chain) {

        String ticket = exchange.getRequest()
                .getQueryParams()
                .getFirst("ticket");

        return ticketValidator.consumeTicket(ticket)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(optionalPayload -> {

                    // Ticket missing, expired or already consumed.
                    if (optionalPayload.isEmpty()) {
                        return unauthorized(exchange);
                    }

                    WebSocketTicketPayload payload = optionalPayload.get();

                    if (payload.userId() == null || payload.userId().isBlank()
                            || payload.email() == null || payload.email().isBlank()
                            || payload.role() == null || payload.role().isBlank()) {
                        return unauthorized(exchange);
                    }

                    // Remove ticket from the forwarded URL.
                    var cleanUri = UriComponentsBuilder
                            .fromUri(exchange.getRequest().getURI())
                            .replaceQueryParam("ticket")
                            .build(true)
                            .toUri();

                    ServerHttpRequest authenticatedRequest =
                            exchange.getRequest().mutate()
                                    .uri(cleanUri)
                                    .headers(headers -> {
                                        removeIdentityHeaders(headers);

                                        headers.set(USER_ID_HEADER, payload.userId());
                                        headers.set(EMAIL_HEADER, payload.email());
                                        headers.set(ROLE_HEADER, payload.role());
                                    })
                                    .build();

                    return chain.filter(
                            exchange.mutate()
                                    .request(authenticatedRequest)
                                    .build()
                    );
                });
    }


    private void removeIdentityHeaders(HttpHeaders headers) {
        headers.remove(USER_ID_HEADER);
        headers.remove(EMAIL_HEADER);
        headers.remove(ROLE_HEADER);
    }

    private boolean isPublicPath(String path) {
        return REGISTER_PATH.equals(path)
                || LOGIN_PATH.equals(path)
                || IDENTITY_HEALTH_PATH.equals(path)
                || "/actuator/health".equals(path)

                // Google OAuth 2.0 endpoints
                || "/api/identity/oauth2/authorization/google".equals(path)
                || "/api/identity/login/oauth2/code/google".equals(path)
                || "/api/identity/auth/oauth/exchange".equals(path);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().set(
                HttpHeaders.WWW_AUTHENTICATE, "Bearer"
        );
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
