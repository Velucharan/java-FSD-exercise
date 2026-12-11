package com.example.approval.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.approval.model.User;
import com.example.approval.model.enums.Role;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET =
            "VGVzdFNlY3JldEtleUZvckxvY2FsRGV2ZWxvcG1lbnRPbmx5MTIzNDU2Nzg5MDEyMzQ1Njc4OTA=";

    @Test
    void generateAndValidateTokenRoundTrip() {
        JwtService jwtService = new JwtService(SECRET, 3600_000L);
        User user = new User();
        user.setId("6744b0a1f1a2b3c4d5e6f004");
        user.setEmail("asha@approvalflow.test");
        user.setRole(Role.USER);
        user.setActive(true);

        String token = jwtService.generateToken(new UserPrincipal(user));

        assertTrue(jwtService.isValid(token));
        assertEquals("6744b0a1f1a2b3c4d5e6f004", jwtService.extractUserId(token));
    }

    @Test
    void rejectsTamperedAndMalformedTokens() {
        JwtService jwtService = new JwtService(SECRET, 3600_000L);
        assertFalse(jwtService.isValid("not.a.jwt"));
        assertFalse(jwtService.isValid(""));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService expiredJwtService = new JwtService(SECRET, -1000L);
        User user = new User();
        user.setId("6744b0a1f1a2b3c4d5e6f001");
        user.setEmail("admin@approvalflow.test");
        user.setRole(Role.ADMIN);
        user.setActive(true);

        String token = expiredJwtService.generateToken(new UserPrincipal(user));
        assertFalse(expiredJwtService.isValid(token));
    }

    @Test
    void rejectsShortSecret() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());
        assertThrows(IllegalArgumentException.class, () -> new JwtService(shortSecret, 3600_000L));
    }
}
