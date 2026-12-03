
package com.example.customer_service.chat_system.config;

import com.example.customer_service.config.GatewayUserPrincipal;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;

@Component
public class GatewayPrincipalHandshakeHandler
        extends DefaultHandshakeHandler {

    @Override
    protected Principal determineUser(
            ServerHttpRequest request,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {

        Object principal = attributes.get(
                GatewayIdentityHandshakeInterceptor.PRINCIPAL_ATTRIBUTE
        );

        if (principal instanceof GatewayUserPrincipal gatewayPrincipal) {
            return gatewayPrincipal;
        }

        return null;
    }
}
