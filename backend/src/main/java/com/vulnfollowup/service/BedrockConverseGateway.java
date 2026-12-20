package com.vulnfollowup.service;

import java.util.List;

import com.vulnfollowup.dto.ApiDtos.AiChatTurnDto;

/**
 * Abstracción del cliente Amazon Bedrock Converse API para facilitar pruebas unitarias
 * deterministas sin depender de credenciales ni conectividad AWS.
 */
public interface BedrockConverseGateway {

    boolean isConfigured();

    String authMode();

    String region();

    String effectiveModelId();

    boolean fallbackOnError();

    String converse(String systemPrompt, List<AiChatTurnDto> sanitizedMessages);
}
