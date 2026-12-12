package system.backend.auth.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.application.DeviceService;
import system.backend.devices.application.InvalidDeviceException;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.auth.PairingTestKeys;

@SpringBootTest
@EnabledIfSystemProperty(named = "integration", matches = "true")
class ChromePairingDatabaseTests {
    private static final String PUBLIC_KEY = PairingTestKeys.publicKey();
    private static final String KEY_ENVELOPE = "encrypted-key-envelope-placeholder-for-test";
    @Autowired AuthService auth;
    @Autowired ChromePairingService pairings;
    @Autowired DeviceService devices;
    @MockitoBean GoogleTokenVerifier googleVerifier;
    @MockitoBean GoogleChromeVerifier chromeVerifier;

    @Test
    void androidApprovalIsRequiredAndCreatesARevocableChromeSession() {
        String subject = "pairing-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, "person@example.com", true, "Alex", null));
        when(chromeVerifier.subject(anyString())).thenReturn(subject);
        var phone = new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "Test phone");
        var owner = auth.registerWithGoogle("test-token", auth.createChallenge().nonce(), phone);
        var request = pairings.start("chrome-google-token", UUID.randomUUID(), "Chrome on laptop", PUBLIC_KEY);

        assertEquals(1, pairings.pending(owner.user().id(), owner.accessToken()).size());
        assertEquals("PENDING", pairings.complete(request.pairingId(), request.requestToken()).status());
        assertThrows(ChromePairingException.class,
                () -> pairings.complete(request.pairingId(), "wrong-secret"));

        pairings.decide(owner.user().id(), owner.accessToken(), request.pairingId(), true, KEY_ENVELOPE);
        var completed = pairings.complete(request.pairingId(), request.requestToken());
        assertEquals("ACTIVE", completed.status());
        assertNotNull(completed.session());
        assertEquals(KEY_ENVELOPE, completed.keyEnvelope());
        assertEquals(owner.user().id(), auth.userForSession(completed.session().accessToken()));
        assertEquals(DevicePlatform.CHROME_EXTENSION, devices.list(owner.user().id(),
                completed.session().accessToken()).stream().filter(d -> d.current()).findFirst().orElseThrow().platform());
        assertThrows(ChromePairingException.class,
                () -> pairings.complete(request.pairingId(), request.requestToken()));
        assertThrows(ChromePairingException.class,
                () -> pairings.pending(owner.user().id(), completed.session().accessToken()));

        devices.remove(owner.user().id(), completed.session().deviceId());
        assertNull(auth.userForSession(completed.session().accessToken()));
        assertFalse(devices.list(owner.user().id(), owner.accessToken()).stream()
                .anyMatch(d -> d.id().equals(completed.session().deviceId())));
    }

    @Test
    void anotherAccountCannotApproveOrSeeTheRequest() {
        String firstSubject = "first-" + UUID.randomUUID();
        String secondSubject = "second-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenAnswer(call ->
                new GoogleIdentity(call.getArgument(0).equals("first") ? firstSubject : secondSubject,
                        null, false, "Friend", null));
        when(chromeVerifier.subject(anyString())).thenReturn(firstSubject);
        var first = auth.registerWithGoogle("first", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "First"));
        var second = auth.registerWithGoogle("second", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "Second"));
        var request = pairings.start("chrome-token", UUID.randomUUID(), "Chrome", PUBLIC_KEY);

        assertEquals(0, pairings.pending(second.user().id(), second.accessToken()).size());
        assertEquals(ChromePairingException.Reason.NOT_FOUND,
                assertThrows(ChromePairingException.class, () -> pairings.decide(
                        second.user().id(), second.accessToken(), request.pairingId(), true, KEY_ENVELOPE)).reason());
        assertEquals("PENDING", pairings.complete(request.pairingId(), request.requestToken()).status());
        assertEquals(1, pairings.pending(first.user().id(), first.accessToken()).size());
    }

    @Test
    void directChromeDeviceRegistrationCannotBypassAndroidApproval() {
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity("bypass-" + UUID.randomUUID(), null, false, "Friend", null));
        var chrome = new DeviceRegistration(UUID.randomUUID(), DevicePlatform.CHROME_EXTENSION,
                DeviceType.BROWSER_EXTENSION, "Chrome");
        assertThrows(InvalidDeviceException.class, () -> auth.registerWithGoogle(
                "google-token", auth.createChallenge().nonce(), chrome));
    }
}
