package com.vulnfollowup.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.vulnfollowup.config.SecurityConfig;
import com.vulnfollowup.config.SecurityCryptoConfig;
import com.vulnfollowup.dto.ApiDtos.AiChatResponseDto;
import com.vulnfollowup.dto.ApiDtos.AiStatusResponseDto;
import com.vulnfollowup.exception.GlobalExceptionHandler;
import com.vulnfollowup.model.User;
import com.vulnfollowup.model.enums.UserRole;
import com.vulnfollowup.repository.UserRepository;
import com.vulnfollowup.security.JwtAuthenticationFilter;
import com.vulnfollowup.security.JwtTokenService;
import com.vulnfollowup.service.BedrockAiService;

@WebMvcTest(controllers = AiAssistantController.class)
@Import({
        SecurityConfig.class,
        SecurityCryptoConfig.class,
        JwtTokenService.class,
        JwtAuthenticationFilter.class,
        GlobalExceptionHandler.class
})
class AiAssistantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtService;

    @MockBean
    private BedrockAiService bedrockAiService;

    @MockBean
    private UserRepository userRepo;

    private User analystUser;

    @BeforeEach
    void init() {
        analystUser = new User("analyst_soc", "carlos@vfu.eu", "Elena Silva", "$2b$12$hash", UserRole.ANALYST);
        analystUser.setId(2);
        when(userRepo.findByUsername("analyst_soc")).thenReturn(Optional.of(analystUser));
    }

    @Test
    @DisplayName("POST /api/ai/chat exige JWT válido (401 sin token)")
    void requiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"Resumir críticas\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/ai/status"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/ai/chat con JWT devuelve respuesta de Amazon Bedrock y valida prompt vacío")
    void chatSuccessAndValidation() throws Exception {
        String token = jwtService.generateToken(analystUser);
        when(bedrockAiService.chat(any(), eq(UserRole.ANALYST))).thenReturn(
                new AiChatResponseDto(
                        "Prioriza VFU-0012 en HostingSur S.L.",
                        "AMAZON_BEDROCK",
                        "eu.amazon.nova-lite-v1:0",
                        "eu-west-1",
                        OffsetDateTime.now(ZoneOffset.UTC)
                )
        );
        when(bedrockAiService.getStatus()).thenReturn(
                new AiStatusResponseDto(true, "eu-west-1", "eu.amazon.nova-lite-v1:0", "BEARER_API_KEY")
        );

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"Resumir vulnerabilidades críticas\",\"history\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("AMAZON_BEDROCK"))
                .andExpect(jsonPath("$.modelId").value("eu.amazon.nova-lite-v1:0"))
                .andExpect(jsonPath("$.reply").value("Prioriza VFU-0012 en HostingSur S.L."));

        mockMvc.perform(get("/api/ai/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bedrockConfigured").value(true))
                .andExpect(jsonPath("$.authMode").value("BEARER_API_KEY"));

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
