package system.backend.auth.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class GoogleTokenVerifierTests {
    private Jwt token(String issuer, String audience, String nonce, Instant expiry) {
        return Jwt.withTokenValue("verified-by-test-decoder")
                .header("alg", "RS256")
                .claim("iss", issuer)
                .claim("aud", List.of(audience))
                .claim("sub", "google-subject-123")
                .claim("nonce", nonce)
                .claim("email", "person@example.com")
                .claim("email_verified", true)
                .claim("name", "Alex")
                .issuedAt(Instant.now().minusSeconds(300))
                .expiresAt(expiry)
                .build();
    }

    @Test
    void acceptsMatchingVerifiedClaims() {
        var verifier = new GoogleTokenVerifier("web-client-id", token -> token(
                "https://accounts.google.com", "web-client-id", "one-time-nonce", Instant.now().plusSeconds(60)));
        var identity = verifier.verify("id-token", "one-time-nonce");
        assertEquals("google-subject-123", identity.subject());
        assertEquals("person@example.com", identity.email());
    }

    @Test
    void rejectsWrongAudienceIssuerNonceAndExpiry() {
        assertThrows(InvalidGoogleTokenException.class, () -> new GoogleTokenVerifier("web-client-id", token ->
                token("https://accounts.google.com", "another-app", "nonce", Instant.now().plusSeconds(60)))
                .verify("id-token", "nonce"));
        assertThrows(InvalidGoogleTokenException.class, () -> new GoogleTokenVerifier("web-client-id", token ->
                token("https://untrusted.example", "web-client-id", "nonce", Instant.now().plusSeconds(60)))
                .verify("id-token", "nonce"));
        assertThrows(InvalidGoogleTokenException.class, () -> new GoogleTokenVerifier("web-client-id", token ->
                token("https://accounts.google.com", "web-client-id", "other", Instant.now().plusSeconds(60)))
                .verify("id-token", "nonce"));
        assertThrows(InvalidGoogleTokenException.class, () -> new GoogleTokenVerifier("web-client-id", token ->
                token("https://accounts.google.com", "web-client-id", "nonce", Instant.now().minusSeconds(120)))
                .verify("id-token", "nonce"));
    }
}
