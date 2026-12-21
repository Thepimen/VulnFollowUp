package com.vulnfollowup.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Registro de endpoints WebSocket nativos sobre TCP (/ws/messages).
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final TcpMessageWebSocketHandler messageWebSocketHandler;
    private final JwtWebSocketHandshakeInterceptor handshakeInterceptor;

    public WebSocketConfig(
            TcpMessageWebSocketHandler messageWebSocketHandler,
            JwtWebSocketHandshakeInterceptor handshakeInterceptor
    ) {
        this.messageWebSocketHandler = messageWebSocketHandler;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(messageWebSocketHandler, "/ws/messages")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns("https://localhost:*", "https://127.0.0.1:*", "http://localhost:*", "http://127.0.0.1:*", "*");
    }
}
