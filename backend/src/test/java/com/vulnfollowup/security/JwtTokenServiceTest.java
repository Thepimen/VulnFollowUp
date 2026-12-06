package com.vulnfollowup.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vulnfollowup.model.User;
import com.vulnfollowup.model.enums.UserRole;

/**
 * Pruebas unitarias exhaustivas para {@link JwtTokenService}:
 * algoritmo HS256 fijado, claims iss/jti/sub/role/exp, rechazo de alg=none, firma manipulada,
 * expiración y longitud mínima de clave de 32 bytes.
 */
class JwtTokenServiceTest {

    private static final String VALID_SECRET = "vulnfollowup-unit-test-hs256-secret-key-2026-min-32-bytes";

    private ObjectMapper objectMapper;
    private JwtTokenService jwtService;
    private User adminUser;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        jwtService = new JwtTokenService(VALID_SECRET, 3600L, objectMapper);
        adminUser = new User("admin_dora", "ciso@vfu.eu", "Elena Vazquez", "$2b$12$hash", UserRole.ADMIN);
        adminUser.setId(1);
    }

    @Test
    @DisplayName("Genera y valida JWT HS256 con claims iss, jti únicos, sub, userId, role y exp")
    void generatesAndValidatesValidTokenWithIssAndUniqueJti() {
        String token1 = jwtService.generateToken(adminUser);
        String token2 = jwtService.generateToken(adminUser);

        JwtTokenService.JwtClaims claims1 = jwtService.validateAndParseClaims(token1);
        JwtTokenService.JwtClaims claims2 = jwtService.validateAndParseClaims(token2);

        assertEquals(1, claims1.userId());
        assertEquals("admin_dora", claims1.username());
        assertEquals(UserRole.ADMIN, claims1.role());
        assertEquals(JwtTokenService.EXPECTED_ISSUER, claims1.issuer());
        assertNotNull(claims1.jti());
        assertNotEquals(claims1.jti(), claims2.jti(), "Cada JWT debe emitir un jti único");
        assertTrue(claims1.expiresAt() > claims1.issuedAt());
    }

    @Test
    @DisplayName("Rechaza secretos menores de 32 bytes y expiraciones no positivas")
    void rejectsShortSecretAndNonPositiveExpiration() {
        assertThrows(IllegalArgumentException.class,
                () -> new JwtTokenService("short-secret", 3600L, objectMapper));
        assertThrows(IllegalArgumentException.class,
                () -> new JwtTokenService(null, 3600L, objectMapper));
        assertThrows(IllegalArgumentException.class,
                () -> new JwtTokenService(VALID_SECRET, 0L, objectMapper));
    }

    @Test
    @DisplayName("Rechaza tokens expirados")
    void rejectsExpiredToken() throws Exception {
        long past = Instant.now().getEpochSecond() - 60;
        String expired = signCustomToken(
                Map.of("alg", "HS256", "typ", "JWT"),
                Map.of("iss", JwtTokenService.EXPECTED_ISSUER, "jti", "id-1", "sub", "admin_dora",
                        "userId", 1, "role", "ADMIN", "iat", past - 3600, "exp", past)
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> jwtService.validateAndParseClaims(expired));
        assertTrue(ex.getMessage().contains("expirado"));
    }

    @Test
    @DisplayName("Rechaza alg=none, firma alterada y formato con segmentos vacíos")
    void rejectsAlgNoneTamperedSignatureAndMalformedSegments() throws Exception {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String algNoneHeader = enc.encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = enc.encodeToString(("{\"iss\":\"vulnfollowup-api\",\"jti\":\"j1\",\"sub\":\"admin_dora\",\"role\":\"ADMIN\",\"exp\":"
                + (Instant.now().getEpochSecond() + 3600) + "}").getBytes(StandardCharsets.UTF_8));

        assertThrows(IllegalArgumentException.class,
                () -> jwtService.validateAndParseClaims(algNoneHeader + "." + payload + "."));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.validateAndParseClaims(algNoneHeader + "." + payload + ".fakeSig"));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.validateAndParseClaims("only.two"));
        assertThrows(IllegalArgumentException.class,
                () -> jwtService.validateAndParseClaims("a.b.c.d"));

        String valid = jwtService.generateToken(adminUser);
        String tampered = valid.substring(0, valid.length() - 4) + "ZZZZ";
        assertThrows(IllegalArgumentException.class, () -> jwtService.validateAndParseClaims(tampered));
    }

    @Test
    @DisplayName("Rechaza ausencia de claims obligatorios (sub, exp, role, jti) o emisor iss distinto")
    void rejectsMissingMandatoryClaimsOrWrongIssuer() throws Exception {
        long future = Instant.now().getEpochSecond() + 3600;
        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");

        String missingSub = signCustomToken(header,
                Map.of("iss", JwtTokenService.EXPECTED_ISSUER, "jti", "j1", "role", "ADMIN", "exp", future));
        assertThrows(IllegalArgumentException.class, () -> jwtService.validateAndParseClaims(missingSub));

        String missingExp = signCustomToken(header,
                Map.of("iss", JwtTokenService.EXPECTED_ISSUER, "jti", "j2", "sub", "admin_dora", "role", "ADMIN"));
        assertThrows(IllegalArgumentException.class, () -> jwtService.validateAndParseClaims(missingExp));

        String missingRole = signCustomToken(header,
                Map.of("iss", JwtTokenService.EXPECTED_ISSUER, "jti", "j3", "sub", "admin_dora", "exp", future));
        assertThrows(IllegalArgumentException.class, () -> jwtService.validateAndParseClaims(missingRole));

        String missingJti = signCustomToken(header,
                Map.of("iss", JwtTokenService.EXPECTED_ISSUER, "sub", "admin_dora", "role", "ADMIN", "exp", future));
        assertThrows(IllegalArgumentException.class, () -> jwtService.validateAndParseClaims(missingJti));

        String wrongIssuer = signCustomToken(header,
                Map.of("iss", "external-untrusted-issuer", "jti", "j4", "sub", "admin_dora", "role", "ADMIN", "exp", future));
        assertThrows(IllegalArgumentException.class, () -> jwtService.validateAndParseClaims(wrongIssuer));
    }

    private String signCustomToken(Map<String, Object> header, Map<String, Object> payload) throws Exception {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String h = enc.encodeToString(objectMapper.writeValueAsBytes(new LinkedHashMap<>(header)));
        String p = enc.encodeToString(objectMapper.writeValueAsBytes(new LinkedHashMap<>(payload)));
        String signingInput = h + "." + p;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(VALID_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = enc.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        return signingInput + "." + sig;
    }
}
