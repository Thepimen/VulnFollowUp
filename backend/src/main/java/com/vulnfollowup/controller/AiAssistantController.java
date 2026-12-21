package com.vulnfollowup.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vulnfollowup.dto.ApiDtos.AiChatRequestDto;
import com.vulnfollowup.dto.ApiDtos.AiChatResponseDto;
import com.vulnfollowup.dto.ApiDtos.AiStatusResponseDto;
import com.vulnfollowup.model.User;
import com.vulnfollowup.model.enums.UserRole;
import com.vulnfollowup.service.BedrockAiService;

import jakarta.validation.Valid;

/**
 * Controlador REST autenticado para el asistente de mitigación defensiva (04 · AI Assistant)
 * conectado a Amazon Bedrock Converse API desde el backend (sin exponer credenciales en clientes).
 */
@RestController
@RequestMapping("/api/ai")
public class AiAssistantController {

    private final BedrockAiService bedrockAiService;

    public AiAssistantController(BedrockAiService bedrockAiService) {
        this.bedrockAiService = bedrockAiService;
    }

    @GetMapping("/status")
    public ResponseEntity<AiStatusResponseDto> getStatus() {
        return ResponseEntity.ok(bedrockAiService.getStatus());
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponseDto> chat(@Valid @RequestBody AiChatRequestDto request) {
        UserRole role = resolveAuthenticatedRole();
        return ResponseEntity.ok(bedrockAiService.chat(request, role));
    }

    private static UserRole resolveAuthenticatedRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User user && user.getRole() != null) {
            return user.getRole();
        }
        return UserRole.VIEWER;
    }
}
