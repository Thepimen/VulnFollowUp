package com.vulnfollowup.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vulnfollowup.dto.ApiDtos.MessageItemDto;
import com.vulnfollowup.dto.ApiDtos.MessageSendRequestDto;
import com.vulnfollowup.dto.ApiDtos.MessageThreadDetailDto;
import com.vulnfollowup.dto.ApiDtos.MessageThreadSummaryDto;
import com.vulnfollowup.model.User;
import com.vulnfollowup.repository.MessageJdbcDao;
import com.vulnfollowup.repository.UserRepository;
import com.vulnfollowup.websocket.TcpMessageWebSocketHandler;

import jakarta.validation.Valid;

/**
 * Controlador REST complementario al canal WebSocket TCP (/ws/messages) para
 * listar hilos vinculados a vulnerabilidades VFU/CVE y persistir mensajes en PostgreSQL.
 */
@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageJdbcDao messageJdbcDao;
    private final UserRepository userRepository;
    private final TcpMessageWebSocketHandler wsHandler;

    public MessageController(
            MessageJdbcDao messageJdbcDao,
            UserRepository userRepository,
            TcpMessageWebSocketHandler wsHandler
    ) {
        this.messageJdbcDao = messageJdbcDao;
        this.userRepository = userRepository;
        this.wsHandler = wsHandler;
    }

    @GetMapping("/threads")
    public ResponseEntity<List<MessageThreadSummaryDto>> listThreads(
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(messageJdbcDao.findAllThreads(search));
    }

    @GetMapping("/threads/{vulnerabilityId}")
    public ResponseEntity<MessageThreadDetailDto> getThreadDetail(
            @PathVariable Integer vulnerabilityId
    ) {
        return ResponseEntity.ok(messageJdbcDao.findThreadDetail(vulnerabilityId));
    }

    @PostMapping("/threads/{vulnerabilityId}/messages")
    public ResponseEntity<MessageItemDto> sendMessage(
            @PathVariable Integer vulnerabilityId,
            @Valid @RequestBody MessageSendRequestDto request
    ) {
        User actingUser = resolveActingUser();
        MessageItemDto saved = messageJdbcDao.insertMessage(
                vulnerabilityId,
                actingUser.getId(),
                request.body(),
                request.evidenceUrl()
        );
        MessageThreadSummaryDto thread = messageJdbcDao.findThreadSummaryByVulnerabilityId(vulnerabilityId);
        wsHandler.broadcastNewMessage(vulnerabilityId, saved, thread);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    private User resolveActingUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof User principal)) {
            throw new SecurityException("Acceso denegado: se requiere un usuario autenticado");
        }
        if (principal.getUsername() != null) {
            return userRepository.findByUsername(principal.getUsername()).orElse(principal);
        }
        return principal;
    }
}
