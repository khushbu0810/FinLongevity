package com.example.customer_service.chat_system.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /**
     * Configuration	Purpose	                            Example
     * /ws-chat	    WebSocket connection endpoint	    Client connects here
     * /app	        Client-to-server message prefix	    /app/chat.send
     * /topic	        Broadcast messages	                /topic/chat/123
     * /queue	        Point-to-point destinations	        /user/queue/messages
     * /user	        User-specific messaging	            /user/queue/messages
     */

    private final GatewayIdentityHandshakeInterceptor handshakeInterceptor;
    private final GatewayPrincipalHandshakeHandler handshakeHandler;

    public WebSocketConfig(
            GatewayIdentityHandshakeInterceptor handshakeInterceptor,
            GatewayPrincipalHandshakeHandler handshakeHandler) {
        this.handshakeInterceptor = handshakeInterceptor;
        this.handshakeHandler = handshakeHandler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {

        registry.addEndpoint("/api/customers/ws-chat")
                .addInterceptors(handshakeInterceptor)
                .setHandshakeHandler(handshakeHandler)
                .setAllowedOrigins("http://localhost:4200");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }
}