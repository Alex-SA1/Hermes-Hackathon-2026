package system.backend.relay.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import system.backend.auth.application.AuthService;
import system.backend.auth.application.GoogleIdentity;
import system.backend.auth.application.GoogleTokenVerifier;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.application.DeviceService;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;

@SpringBootTest
@EnabledIfSystemProperty(named = "integration", matches = "true")
class RelayDatabaseTests {
    @Autowired AuthService auth;
    @Autowired DeviceService devices;
    @Autowired RelayService relay;
    @MockitoBean GoogleTokenVerifier googleVerifier;

    @Test
    void duplicateUploadFetchAndAcknowledgeAreBoundToRecipientDevice() {
        String subject = "relay-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, null, false, "Friend", null));
        var sender = auth.registerWithGoogle("token", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "Sender"));
        var recipient = auth.loginWithGoogle("token", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.TABLET, "Recipient"));
        var nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[12]);
        var ciphertext = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);
        var request = new RelayService.UploadRequest(UUID.randomUUID(), recipient.deviceId(), nonce, ciphertext);

        var first = relay.upload(sender.user().id(), sender.accessToken(), request);
        var duplicate = relay.upload(sender.user().id(), sender.accessToken(), request);
        assertEquals(first.sequence(), duplicate.sequence());
        assertTrue(duplicate.duplicate());
        assertEquals(1, relay.fetch(sender.user().id(), recipient.accessToken(), 0, 100).messages().size());
        assertEquals(0, relay.fetch(sender.user().id(), sender.accessToken(), 0, 100).messages().size());
        assertEquals(RelayException.Reason.CONFLICT, assertThrows(RelayException.class,
                () -> relay.upload(sender.user().id(), sender.accessToken(),
                        new RelayService.UploadRequest(request.id(), recipient.deviceId(), nonce,
                                Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[33])))).reason());
        assertEquals(RelayException.Reason.INVALID, assertThrows(RelayException.class,
                () -> relay.acknowledge(sender.user().id(), recipient.accessToken(), first.sequence() + 1)).reason());

        assertEquals(first.sequence(), relay.acknowledge(sender.user().id(), recipient.accessToken(), first.sequence()));
        assertTrue(relay.fetch(sender.user().id(), recipient.accessToken(), 0, 100).messages().isEmpty());
        assertTrue(relay.upload(sender.user().id(), sender.accessToken(), request).duplicate());
        devices.remove(sender.user().id(), recipient.deviceId());
        assertTrue(relay.upload(sender.user().id(), sender.accessToken(), request).duplicate());
        assertEquals(RelayException.Reason.INVALID, assertThrows(RelayException.class,
                () -> relay.upload(sender.user().id(), sender.accessToken(),
                        new RelayService.UploadRequest(UUID.randomUUID(), recipient.deviceId(), nonce, ciphertext))).reason());
    }

    @Test
    void anotherAccountCannotReadOrTargetAnOwnedDevice() {
        when(googleVerifier.verify(anyString(), anyString())).thenAnswer(call ->
                new GoogleIdentity("relay-" + call.getArgument(0), null, false, "Friend", null));
        String firstId = UUID.randomUUID().toString();
        String secondId = UUID.randomUUID().toString();
        var first = auth.registerWithGoogle(firstId, auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "First"));
        var second = auth.registerWithGoogle(secondId, auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "Second"));
        var nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[12]);
        var ciphertext = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);
        assertEquals(RelayException.Reason.INVALID, assertThrows(RelayException.class,
                () -> relay.upload(first.user().id(), first.accessToken(),
                        new RelayService.UploadRequest(UUID.randomUUID(), second.deviceId(), nonce, ciphertext))).reason());
        assertTrue(relay.fetch(second.user().id(), second.accessToken(), 0, 100).messages().isEmpty());
    }
}
