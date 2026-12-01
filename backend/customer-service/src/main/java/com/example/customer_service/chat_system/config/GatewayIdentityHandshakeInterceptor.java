
package com.example.customer_service.chat_system.config;

import com.example.customer_service.config.GatewayUserPrincipal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Component
public class GatewayIdentityHandshakeInterceptor
        implements HandshakeInterceptor {

    public static final String PRINCIPAL_ATTRIBUTE = "GATEWAY_USER_PRINCIPAL";

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes) {
        HttpHeaders headers = request.getHeaders();
        String userId = headers.getFirst("X-Authenticated-User-Id");
        String email = headers.getFirst("X-Authenticated-User-Email");
        String role = headers.getFirst("X-Authenticated-User-Role");

        if (userId == null || userId.isBlank()
                || email == null || email.isBlank()
                || role == null || role.isBlank()) {
            return false;
        }

        GatewayUserPrincipal principal = new GatewayUserPrincipal(userId, email, role);
        attributes.put(PRINCIPAL_ATTRIBUTE, principal);
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {
        // No post-handshake action required.
    }
}
