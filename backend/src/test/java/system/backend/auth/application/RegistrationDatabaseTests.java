package system.backend.auth.application;

import system.backend.auth.persistence.repository.ExternalIdentityRepository;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.application.DeviceService;
import system.backend.devices.application.InvalidDeviceException;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;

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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@EnabledIfSystemProperty(named = "integration", matches = "true")
class RegistrationDatabaseTests {
    @Autowired AuthService auth;
    @Autowired ExternalIdentityRepository identities;
    @Autowired RegisteredDeviceRepository registeredDevices;
    @Autowired DeviceService devices;
    @MockitoBean GoogleTokenVerifier googleVerifier;

    @Test
    @Transactional
    void registersOnceAndRejectsReplayedChallenge() {
        String subject = "database-test-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, "person@example.com", true, "Alex", null));

        var firstChallenge = auth.createChallenge();
        var installationId = UUID.randomUUID();
        var device = new DeviceRegistration(installationId, DevicePlatform.ANDROID, DeviceType.PHONE, "Test phone");
        var first = auth.registerWithGoogle("test-token", firstChallenge.nonce(), device);
        assertTrue(first.newUser());
        assertNotNull(first.deviceId());
        assertNotNull(auth.userForSession(first.accessToken()));
        assertEquals(first.user().id(), auth.userForSession(first.accessToken()));
        assertThrows(InvalidGoogleTokenException.class,
                () -> auth.registerWithGoogle("test-token", firstChallenge.nonce(), device));

        var secondChallenge = auth.createChallenge();
        var second = auth.loginWithGoogle("test-token", secondChallenge.nonce(), device);
        assertFalse(second.newUser());
        assertEquals(first.user().id(), second.user().id());
        assertEquals(first.deviceId(), second.deviceId());
        assertEquals(1, devices.list(first.user().id(), second.accessToken()).size());
        assertTrue(devices.list(first.user().id(), second.accessToken()).getFirst().current());
        assertEquals(1, identities.countByProviderAndProviderSubject("google", subject));

        devices.remove(first.user().id(), first.deviceId());
        assertNull(auth.userForSession(first.accessToken()));
        assertNull(auth.userForSession(second.accessToken()));
        assertTrue(devices.list(first.user().id(), first.accessToken()).isEmpty());
        assertTrue(registeredDevices.findById(first.deviceId()).isPresent());

        var third = auth.loginWithGoogle("test-token", auth.createChallenge().nonce(), device);
        assertEquals(first.deviceId(), third.deviceId());
        assertEquals(1, devices.list(first.user().id(), third.accessToken()).size());
        auth.revokeSession(third.accessToken());
        assertNull(auth.userForSession(third.accessToken()));
    }

    @Test
    @Transactional
    void loginDoesNotCreateAnUnknownIdentity() {
        String subject = "unknown-login-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, "person@example.com", true, "Alex", null));

        var challenge = auth.createChallenge();
        var device = new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.TABLET, "Test tablet");
        assertThrows(InvalidGoogleTokenException.class,
                () -> auth.loginWithGoogle("test-token", challenge.nonce(), device));
        assertEquals(0, identities.countByProviderAndProviderSubject("google", subject));
    }

    @Test
    void invalidDeviceRollsBackNewAccount() {
        String subject = "invalid-device-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, null, false, "Alex", null));

        assertThrows(InvalidDeviceException.class,
                () -> auth.registerWithGoogle("test-token", auth.createChallenge().nonce(), null));
        assertEquals(0, identities.countByProviderAndProviderSubject("google", subject));
    }
}
