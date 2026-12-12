package system.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@EnabledIfSystemProperty(named = "integration", matches = "true")
class RegistrationDatabaseTests {
    @Autowired AuthService auth;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean GoogleTokenVerifier googleVerifier;

    @Test
    @Transactional
    void registersOnceAndRejectsReplayedChallenge() {
        String subject = "database-test-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, "person@example.com", true, "Alex", null));

        var firstChallenge = auth.createChallenge();
        var first = auth.registerWithGoogle("test-token", firstChallenge.nonce());
        assertTrue(first.newUser());
        assertNotNull(auth.userForSession(first.accessToken()));
        assertEquals(first.user().id(), auth.userForSession(first.accessToken()));
        assertThrows(InvalidGoogleTokenException.class,
                () -> auth.registerWithGoogle("test-token", firstChallenge.nonce()));

        var secondChallenge = auth.createChallenge();
        var second = auth.loginWithGoogle("test-token", secondChallenge.nonce());
        assertFalse(second.newUser());
        assertEquals(first.user().id(), second.user().id());
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM external_identities
                WHERE provider = 'google' AND provider_subject = ?
                """, Integer.class, subject));

        auth.revokeSession(second.accessToken());
        assertNull(auth.userForSession(second.accessToken()));
    }

    @Test
    @Transactional
    void loginDoesNotCreateAnUnknownIdentity() {
        String subject = "unknown-login-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, "person@example.com", true, "Alex", null));

        var challenge = auth.createChallenge();
        assertThrows(InvalidGoogleTokenException.class,
                () -> auth.loginWithGoogle("test-token", challenge.nonce()));
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM external_identities
                WHERE provider = 'google' AND provider_subject = ?
                """, Integer.class, subject));
    }
}
