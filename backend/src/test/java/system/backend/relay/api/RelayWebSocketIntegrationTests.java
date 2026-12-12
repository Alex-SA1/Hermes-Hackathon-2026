package system.backend.relay.api;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import system.backend.auth.application.AuthSessionService;
import system.backend.auth.persistence.entity.AppUser;
import system.backend.auth.persistence.repository.AppUserRepository;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.entity.RegisteredDevice;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;
import system.backend.relay.application.RelayService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfSystemProperty(named = "integration", matches = "true")
class RelayWebSocketIntegrationTests {
    @LocalServerPort int port;
    @Autowired AppUserRepository users;
    @Autowired RegisteredDeviceRepository devices;
    @Autowired AuthSessionService sessions;
    @Autowired RelayService relay;
    @Autowired SimpUserRegistry usersOnline;

    @Test
    void targetDeviceSubscriptionReceivesCommittedCursorHint() throws Exception {
        UUID userId = UUID.randomUUID();
        users.saveAndFlush(new AppUser(userId, "Socket owner"));
        var sender = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.PHONE, "Sender"));
        var recipient = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.TABLET, "Recipient"));
        String senderToken = token();
        String recipientToken = token();
        sessions.create(userId, sender.getId(), senderToken, Instant.now().plusSeconds(3600));
        sessions.create(userId, recipient.getId(), recipientToken, Instant.now().plusSeconds(3600));
        CompletableFuture<String> signal = new CompletableFuture<>();
        HttpClient client = HttpClient.newHttpClient();
        WebSocket socket = null;
        try {
            socket = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws"), new WebSocket.Listener() {
                        private final StringBuilder fragments = new StringBuilder();
                        @Override public void onOpen(WebSocket ws) {
                            ws.sendText("CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer "
                                    + recipientToken + "\n\n\0", true);
                            ws.request(1);
                        }
                        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                            fragments.append(data);
                            if (last) {
                                String frame = fragments.toString().stripLeading();
                                fragments.setLength(0);
                                if (frame.startsWith("CONNECTED"))
                                    ws.sendText("SUBSCRIBE\nid:relay\ndestination:/user/queue/relay\n\n\0", true);
                                else if (frame.startsWith("MESSAGE")) signal.complete(frame);
                            }
                            ws.request(1);
                            return CompletableFuture.completedFuture(null);
                        }
                        @Override public void onError(WebSocket ws, Throwable error) {
                            signal.completeExceptionally(error);
                        }
                    }).get(5, TimeUnit.SECONDS);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean registered = false;
            while (System.nanoTime() < deadline) {
                var user = usersOnline.getUser(recipient.getId().toString());
                registered = user != null && user.getSessions().stream()
                        .flatMap(session -> session.getSubscriptions().stream())
                        .anyMatch(subscription -> "/user/queue/relay".equals(subscription.getDestination()));
                if (registered) break;
                Thread.sleep(25);
            }
            assertTrue(registered, "private subscription was not registered");
            relay.upload(userId, senderToken, new RelayService.UploadRequest(UUID.randomUUID(), recipient.getId(),
                    Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[12]),
                    Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32])));
            assertTrue(signal.get(5, TimeUnit.SECONDS).contains("\"cursor\":1"));
        } finally {
            if (socket != null) socket.abort();
            client.shutdownNow();
            users.deleteById(userId);
        }
    }

    private static String token() { return UUID.randomUUID().toString().replace("-", "") + "abcdefghijk"; }
}
