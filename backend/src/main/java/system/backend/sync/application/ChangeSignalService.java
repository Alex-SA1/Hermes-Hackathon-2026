package system.backend.sync.application;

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
import system.backend.devices.persistence.repository.DevicePushTokenRepository;

@Service
public class ChangeSignalService {
    private static final Logger log = LoggerFactory.getLogger(ChangeSignalService.class);
    private final SimpMessagingTemplate webSocket;
    private final Optional<FirebaseMessaging> firebase;
    private final DevicePushTokenRepository tokens;

    public ChangeSignalService(SimpMessagingTemplate webSocket, Optional<FirebaseMessaging> firebase,
                               DevicePushTokenRepository tokens) {
        this.webSocket = webSocket; this.firebase = firebase; this.tokens = tokens;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChange(ChangeRecorder.ChangeCommitted change) {
        var signal = new Signal(change.sequence());
        webSocket.convertAndSendToUser(change.userId().toString(), "/queue/sync", signal);
        firebase.ifPresent(sender -> {
            for (var token : tokens.findByUserId(change.userId())) {
                try {
                    sender.send(Message.builder().setToken(token.getToken())
                            .putData("type", "sync").putData("cursor", Long.toString(change.sequence())).build());
                } catch (FirebaseMessagingException ex) {
                    if (ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED)
                        tokens.deleteById(token.getDeviceId());
                    else log.warn("FCM sync signal failed userId={} deviceId={} code={}",
                            change.userId(), token.getDeviceId(), ex.getMessagingErrorCode());
                }
            }
        });
    }
    public record Signal(long cursor) { }
}
