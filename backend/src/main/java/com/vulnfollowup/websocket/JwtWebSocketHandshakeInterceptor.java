package com.vulnfollowup.websocket;

import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import com.vulnfollowup.model.User;
import com.vulnfollowup.repository.UserRepository;
import com.vulnfollowup.security.JwtTokenService;

/**
 * Interceptor del handshake HTTP -> WebSocket sobre TCP (/ws/messages).
 * Valida el token JWT desde el query param {@code ?token=...} o la cabecera
 * {@code Authorization: Bearer ...} y almacena la identidad RBAC en los atributos de sesión.
 */
@Component
public class JwtWebSocketHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "ws_user_id";
    public static final String ATTR_USERNAME = "ws_username";
    public static final String ATTR_FULL_NAME = "ws_full_name";
    public static final String ATTR_ROLE = "ws_role";

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenService jwtTokenService;
    private final UserRepository userRepository;

    public JwtWebSocketHandshakeInterceptor(
            JwtTokenService jwtTokenService,
            UserRepository userRepository
    ) {
        this.jwtTokenService = jwtTokenService;
        this.userRepository = userRepository;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        String token = extractToken(request);
        if (token == null || token.isBlank()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        try {
            JwtTokenService.JwtClaims claims = jwtTokenService.validateAndParseClaims(token);
            Optional<User> dbUser = userRepository.findByUsername(claims.username());

            Integer userId;
            String username;
            String fullName;
            String role;

            if (dbUser.isPresent()) {
                User user = dbUser.get();
                if (!user.isActive()) {
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return false;
                }
                userId = user.getId();
                username = user.getUsername();
                fullName = user.getFullName();
                role = user.getRole() != null ? user.getRole().name() : claims.role().name();
            } else {
                userId = claims.userId();
                username = claims.username();
                fullName = claims.username();
                role = claims.role().name();
            }

            if (userId == null) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            attributes.put(ATTR_USER_ID, userId);
            attributes.put(ATTR_USERNAME, username);
            attributes.put(ATTR_FULL_NAME, fullName);
            attributes.put(ATTR_ROLE, role);
            return true;
        } catch (RuntimeException ex) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
        // Sin acciones adicionales tras completar el upgrade TCP a WebSocket RFC 6455.
    }

    private static String extractToken(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            return authHeader.substring(BEARER_PREFIX.length()).trim();
        }
        if (request instanceof ServletServerHttpRequest servletRequest) {
            String queryToken = servletRequest.getServletRequest().getParameter("token");
            if (queryToken != null && !queryToken.isBlank()) {
                return queryToken.trim();
            }
        }
        return null;
    }
}
