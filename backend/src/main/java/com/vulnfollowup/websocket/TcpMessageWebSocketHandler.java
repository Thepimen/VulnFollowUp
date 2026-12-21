package com.vulnfollowup.websocket;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vulnfollowup.dto.ApiDtos.MessageItemDto;
import com.vulnfollowup.dto.ApiDtos.MessageThreadSummaryDto;
import com.vulnfollowup.dto.ApiDtos.WsMessageFrameDto;
import com.vulnfollowup.repository.MessageJdbcDao;

/**
 * Handler WebSocket sobre TCP (RFC 6455) para mensajería vinculada a vulnerabilidades VFU/CVE.
 * Mantiene un registro thread-safe de sesiones TCP abiertas y sincroniza los envíos por sesión.
 */
@Component
public class TcpMessageWebSocketHandler extends TextWebSocketHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(TcpMessageWebSocketHandler.class);

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final MessageJdbcDao messageJdbcDao;

    public TcpMessageWebSocketHandler(
            ObjectMapper objectMapper,
            MessageJdbcDao messageJdbcDao
    ) {
        this.objectMapper = objectMapper;
        this.messageJdbcDao = messageJdbcDao;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);
        sendFrame(session, new WsMessageFrameDto(
                "CONNECTED",
                null,
                null,
                null,
                OffsetDateTime.now(ZoneOffset.UTC)
        ));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage textMessage) {
        String raw = textMessage.getPayload();
        if (raw == null || raw.isBlank()) {
            return;
        }

        try {
            JsonNode node = objectMapper.readTree(raw);
            String type = node.path("type").asText("").trim().toUpperCase();

            if ("PING".equals(type)) {
                sendFrame(session, new WsMessageFrameDto(
                        "PONG",
                        null,
                        null,
                        null,
                        OffsetDateTime.now(ZoneOffset.UTC)
                ));
                return;
            }

            if ("SEND_MESSAGE".equals(type)) {
                handleSendMessage(session, node);
            }
        } catch (Exception ex) {
            LOGGER.warn("Error procesando frame WebSocket TCP (sessionId={}): {}", session.getId(), ex.getMessage());
            sendErrorFrame(session, ex.getMessage() != null ? ex.getMessage() : "Frame WebSocket inválido");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        sessions.remove(session.getId());
        LOGGER.debug("Error de transporte WebSocket TCP (sessionId={}): {}", session.getId(), exception.getMessage());
    }

    public void broadcastNewMessage(
            Integer vulnerabilityId,
            MessageItemDto message,
            MessageThreadSummaryDto thread
    ) {
        WsMessageFrameDto frame = new WsMessageFrameDto(
                "MESSAGE_CREATED",
                vulnerabilityId,
                message,
                thread,
                OffsetDateTime.now(ZoneOffset.UTC)
        );
        String json;
        try {
            json = objectMapper.writeValueAsString(frame);
        } catch (Exception ex) {
            LOGGER.error("No se pudo serializar WsMessageFrameDto: {}", ex.getMessage());
            return;
        }

        for (WebSocketSession ws : sessions.values()) {
            if (!ws.isOpen()) {
                sessions.remove(ws.getId());
                continue;
            }
            sendRawJson(ws, json);
        }
    }

    private void handleSendMessage(WebSocketSession session, JsonNode node) {
        Object userIdAttr = session.getAttributes().get(JwtWebSocketHandshakeInterceptor.ATTR_USER_ID);
        if (!(userIdAttr instanceof Integer senderId)) {
            sendErrorFrame(session, "Sesión WebSocket sin identidad JWT válida");
            return;
        }

        if (!node.hasNonNull("vulnerabilityId")) {
            sendErrorFrame(session, "El campo vulnerabilityId es obligatorio");
            return;
        }

        int vulnerabilityId = node.get("vulnerabilityId").asInt();
        String body = node.path("body").asText("").trim();
        if (body.isEmpty() || body.length() > 2000) {
            sendErrorFrame(session, "El mensaje debe tener entre 1 y 2000 caracteres");
            return;
        }

        String evidenceUrl = node.hasNonNull("evidenceUrl") ? node.get("evidenceUrl").asText(null) : null;
        if (evidenceUrl != null && evidenceUrl.length() > 255) {
            sendErrorFrame(session, "evidenceUrl no puede superar 255 caracteres");
            return;
        }

        MessageItemDto saved = messageJdbcDao.insertMessage(vulnerabilityId, senderId, body, evidenceUrl);
        MessageThreadSummaryDto thread = messageJdbcDao.findThreadSummaryByVulnerabilityId(vulnerabilityId);
        broadcastNewMessage(vulnerabilityId, saved, thread);
    }

    private void sendFrame(WebSocketSession session, WsMessageFrameDto frame) {
        try {
            sendRawJson(session, objectMapper.writeValueAsString(frame));
        } catch (Exception ex) {
            LOGGER.warn("Error serializando frame WebSocket: {}", ex.getMessage());
        }
    }

    private void sendErrorFrame(WebSocketSession session, String errorMessage) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "type", "ERROR",
                    "error", errorMessage,
                    "timestamp", OffsetDateTime.now(ZoneOffset.UTC).toString()
            ));
            sendRawJson(session, json);
        } catch (Exception ex) {
            LOGGER.warn("Error enviando frame ERROR WebSocket: {}", ex.getMessage());
        }
    }

    private void sendRawJson(WebSocketSession session, String json) {
        synchronized (session) {
            if (!session.isOpen()) {
                sessions.remove(session.getId());
                return;
            }
            try {
                session.sendMessage(new TextMessage(json));
            } catch (IOException ex) {
                sessions.remove(session.getId());
                LOGGER.debug("Sesión WebSocket cerrada durante envío: {}", session.getId());
            }
        }
    }
}
