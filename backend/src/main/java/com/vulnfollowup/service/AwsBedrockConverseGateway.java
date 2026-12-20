package com.vulnfollowup.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vulnfollowup.dto.ApiDtos.AiChatTurnDto;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;

/**
 * Implementación de {@link BedrockConverseGateway} sobre Amazon Bedrock Runtime Converse API.
 * Soporta de forma transparente:
 * 1) Bedrock API Key (Bearer token vía {@code AWS_BEARER_TOKEN_BEDROCK}).
 * 2) Credenciales IAM o AWS Academy Learner Lab ({@code AWS_ACCESS_KEY_ID},
 *    {@code AWS_SECRET_ACCESS_KEY} y opcionalmente {@code AWS_SESSION_TOKEN}).
 * 3) Cadena estándar de credenciales AWS ({@code ~/.aws/credentials}, perfil o IAM Role).
 * Nunca registra ni expone tokens ni claves secretas en logs.
 */
@Component
public class AwsBedrockConverseGateway implements BedrockConverseGateway {

    private final boolean enabled;
    private final String region;
    private final String configuredModelId;
    private final int maxTokens;
    private final float temperature;
    private final String bearerToken;
    private final String accessKeyId;
    private final String secretAccessKey;
    private final String sessionToken;
    private final boolean useDefaultChain;
    private final boolean fallbackOnError;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AwsBedrockConverseGateway(
            @Value("${app.ai.bedrock.enabled:true}") boolean enabled,
            @Value("${app.ai.bedrock.region:eu-west-1}") String region,
            @Value("${app.ai.bedrock.model-id:eu.amazon.nova-lite-v1:0}") String configuredModelId,
            @Value("${app.ai.bedrock.max-tokens:700}") int maxTokens,
            @Value("${app.ai.bedrock.temperature:0.2}") float temperature,
            @Value("${app.ai.bedrock.bearer-token:}") String bearerToken,
            @Value("${app.ai.bedrock.access-key-id:}") String accessKeyId,
            @Value("${app.ai.bedrock.secret-access-key:}") String secretAccessKey,
            @Value("${app.ai.bedrock.session-token:}") String sessionToken,
            @Value("${app.ai.bedrock.use-default-chain:false}") boolean useDefaultChain,
            @Value("${app.ai.bedrock.fallback-on-error:true}") boolean fallbackOnError,
            ObjectMapper objectMapper
    ) {
        this.enabled = enabled;
        this.region = (region == null || region.isBlank()) ? "eu-west-1" : region.trim();
        this.configuredModelId = (configuredModelId == null || configuredModelId.isBlank())
                ? "eu.amazon.nova-lite-v1:0"
                : configuredModelId.trim();
        this.maxTokens = Math.max(64, Math.min(2048, maxTokens));
        this.temperature = Math.max(0.0f, Math.min(1.0f, temperature));
        this.bearerToken = bearerToken == null ? "" : bearerToken.trim();
        this.accessKeyId = accessKeyId == null ? "" : accessKeyId.trim();
        this.secretAccessKey = secretAccessKey == null ? "" : secretAccessKey.trim();
        this.sessionToken = sessionToken == null ? "" : sessionToken.trim();
        this.useDefaultChain = useDefaultChain;
        this.fallbackOnError = fallbackOnError;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public boolean isConfigured() {
        return enabled && !"UNCONFIGURED".equals(authMode());
    }

    @Override
    public String authMode() {
        if (!enabled) {
            return "UNCONFIGURED";
        }
        if (!bearerToken.isBlank()) {
            return "BEARER_API_KEY";
        }
        if (!accessKeyId.isBlank() && !secretAccessKey.isBlank()) {
            return sessionToken.isBlank() ? "IAM_BASIC_CREDENTIALS" : "IAM_SESSION_CREDENTIALS";
        }
        if (useDefaultChain || hasLocalAwsCredentials()) {
            return "DEFAULT_AWS_CHAIN";
        }
        return "UNCONFIGURED";
    }

    @Override
    public String region() {
        return region;
    }

    @Override
    public String effectiveModelId() {
        return adaptModelIdForRegion(configuredModelId, region);
    }

    @Override
    public boolean fallbackOnError() {
        return fallbackOnError;
    }

    /**
     * Adapta el prefijo de inferencia cruzada por defecto de Amazon Nova Lite según la región
     * ({@code eu-*} -> {@code eu.}, {@code us-*} -> {@code us.}, {@code ap-*} -> {@code apac.}).
     */
    static String adaptModelIdForRegion(String modelId, String region) {
        if (modelId == null || modelId.isBlank()) {
            return "eu.amazon.nova-lite-v1:0";
        }
        String trimmedModel = modelId.trim();
        String lowerRegion = region == null ? "" : region.trim().toLowerCase(Locale.ROOT);
        if ("eu.amazon.nova-lite-v1:0".equals(trimmedModel)) {
            if (lowerRegion.startsWith("us-")) {
                return "us.amazon.nova-lite-v1:0";
            }
            if (lowerRegion.startsWith("ap-")) {
                return "apac.amazon.nova-lite-v1:0";
            }
        }
        return trimmedModel;
    }

    @Override
    public String converse(String systemPrompt, List<AiChatTurnDto> sanitizedMessages) {
        if (!isConfigured()) {
            throw new IllegalStateException("Amazon Bedrock no está configurado en el backend");
        }
        if ("BEARER_API_KEY".equals(authMode())) {
            return converseWithBearerToken(systemPrompt, sanitizedMessages);
        }
        return converseWithAwsSdk(systemPrompt, sanitizedMessages);
    }

    private String converseWithBearerToken(String systemPrompt, List<AiChatTurnDto> sanitizedMessages) {
        String encodedModel = URLEncoder.encode(effectiveModelId(), StandardCharsets.UTF_8);
        String endpoint = "https://bedrock-runtime." + region + ".amazonaws.com/model/" + encodedModel + "/converse";

        List<Map<String, Object>> msgList = new ArrayList<>();
        for (AiChatTurnDto turn : sanitizedMessages) {
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("role", turn.role());
            msg.put("content", List.of(Map.of("text", turn.text())));
            msgList.add(msg);
        }

        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("system", List.of(Map.of("text", systemPrompt)));
        bodyMap.put("messages", msgList);
        bodyMap.put("inferenceConfig", Map.of(
                "maxTokens", maxTokens,
                "temperature", temperature
        ));

        try {
            String jsonBody = objectMapper.writeValueAsString(bodyMap);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer " + bearerToken)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Amazon Bedrock HTTP " + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contentArray = root.path("output").path("message").path("content");
            StringBuilder textOut = new StringBuilder();
            if (contentArray.isArray()) {
                for (JsonNode block : contentArray) {
                    JsonNode textNode = block.path("text");
                    if (textNode.isTextual() && !textNode.asText().isBlank()) {
                        if (!textOut.isEmpty()) {
                            textOut.append("\n\n");
                        }
                        textOut.append(textNode.asText().trim());
                    }
                }
            }
            if (textOut.isEmpty()) {
                throw new IllegalStateException("Amazon Bedrock devolvió una respuesta vacía");
            }
            return textOut.toString();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Petición interrumpida hacia Amazon Bedrock", ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Error de red comunicando con Amazon Bedrock", ex);
        }
    }

    private String converseWithAwsSdk(String systemPrompt, List<AiChatTurnDto> sanitizedMessages) {
        AwsCredentialsProvider credentialsProvider = buildCredentialsProvider();
        try (BedrockRuntimeClient client = BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .credentialsProvider(credentialsProvider)
                .build()) {

            List<Message> sdkMessages = new ArrayList<>();
            for (AiChatTurnDto turn : sanitizedMessages) {
                ConversationRole role = "assistant".equals(turn.role())
                        ? ConversationRole.ASSISTANT
                        : ConversationRole.USER;
                sdkMessages.add(Message.builder()
                        .role(role)
                        .content(ContentBlock.fromText(turn.text()))
                        .build());
            }

            ConverseRequest converseRequest = ConverseRequest.builder()
                    .modelId(effectiveModelId())
                    .system(SystemContentBlock.fromText(systemPrompt))
                    .messages(sdkMessages)
                    .inferenceConfig(InferenceConfiguration.builder()
                            .maxTokens(maxTokens)
                            .temperature(temperature)
                            .build())
                    .build();

            ConverseResponse response = client.converse(converseRequest);
            StringBuilder textOut = new StringBuilder();
            if (response.output() != null && response.output().message() != null) {
                for (ContentBlock block : response.output().message().content()) {
                    if (block.text() != null && !block.text().isBlank()) {
                        if (!textOut.isEmpty()) {
                            textOut.append("\n\n");
                        }
                        textOut.append(block.text().trim());
                    }
                }
            }
            if (textOut.isEmpty()) {
                throw new IllegalStateException("Amazon Bedrock devolvió una respuesta vacía");
            }
            return textOut.toString();
        }
    }

    private AwsCredentialsProvider buildCredentialsProvider() {
        if (!accessKeyId.isBlank() && !secretAccessKey.isBlank()) {
            if (!sessionToken.isBlank()) {
                return StaticCredentialsProvider.create(
                        AwsSessionCredentials.create(accessKeyId, secretAccessKey, sessionToken)
                );
            }
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(accessKeyId, secretAccessKey)
            );
        }
        return DefaultCredentialsProvider.create();
    }

    private static boolean hasLocalAwsCredentials() {
        String envKey = System.getenv("AWS_ACCESS_KEY_ID");
        if (envKey != null && !envKey.isBlank()) {
            return true;
        }
        String home = System.getProperty("user.home");
        if (home != null && !home.isBlank()) {
            return Files.exists(Path.of(home, ".aws", "credentials"));
        }
        return false;
    }
}
