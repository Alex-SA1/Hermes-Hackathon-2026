package system.backend.relay.application;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import system.backend.devices.application.DevicePushService;

@Service
public class RelaySignalService {
    private static final Logger log = LoggerFactory.getLogger(RelaySignalService.class);
    private final SimpMessagingTemplate webSocket;
    private final Optional<FirebaseMessaging> firebase;
    private final DevicePushService push;

    public RelaySignalService(SimpMessagingTemplate webSocket, Optional<FirebaseMessaging> firebase, DevicePushService push) {
        this.webSocket = webSocket; this.firebase = firebase; this.push = push;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQueued(RelayService.RelayQueued queued) {
        webSocket.convertAndSendToUser(queued.recipientDeviceId().toString(), "/queue/relay",
                new Signal(queued.recipientDeviceId().toString(), queued.sequence()));
        firebase.ifPresent(sender -> push.tokenForDevice(queued.recipientDeviceId()).ifPresent(token -> {
            try {
                sender.send(Message.builder().setToken(token).putData("type", "relay")
                        .putData("cursor", Long.toString(queued.sequence())).build());
            } catch (FirebaseMessagingException ex) {
                if (ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED)
                    push.discardInvalid(queued.recipientDeviceId());
                else
                    log.warn("FCM relay signal failed deviceId={} code={}", queued.recipientDeviceId(), ex.getMessagingErrorCode());
            }
        }));
    }

    public record Signal(String recipientDeviceId, long cursor) { }
}
