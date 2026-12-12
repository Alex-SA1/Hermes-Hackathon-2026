package system.backend.relay.application;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import system.backend.devices.application.DevicePushService;

/** Tells a device that something is waiting. A signal is only a hint and carries no content. */
@Service
public class RelaySignalService {
    private static final Logger log = LoggerFactory.getLogger(RelaySignalService.class);
    private final SimpMessagingTemplate webSocket;
    private final Optional<FirebaseMessaging> firebase;
    private final DevicePushService push;

    public RelaySignalService(SimpMessagingTemplate webSocket, Optional<FirebaseMessaging> firebase,
                              DevicePushService push) {
        this.webSocket = webSocket;
        this.firebase = firebase;
        this.push = push;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQueued(RelayService.EnvelopeQueued queued) {
        webSocket.convertAndSendToUser(queued.userId().toString(), "/queue/relay",
                new Signal(queued.targetDeviceId()));
        firebase.ifPresent(sender -> push.tokenFor(queued.targetDeviceId())
                .ifPresent(token -> send(sender, queued.targetDeviceId(), token)));
    }

    private void send(FirebaseMessaging sender, UUID deviceId, String token) {
        try {
            sender.send(Message.builder().setToken(token).putData("type", "relay").build());
        } catch (FirebaseMessagingException ex) {
            if (ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) push.forget(deviceId);
            else log.warn("FCM relay signal failed deviceId={} code={}", deviceId, ex.getMessagingErrorCode());
        }
    }

    public record Signal(UUID targetDeviceId) { }
}
