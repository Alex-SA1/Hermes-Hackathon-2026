package system.backend.relay.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import system.backend.devices.application.DeviceService;
import system.backend.relay.persistence.repository.RelayMessageRepository;

@Component
public class RelayDeviceLifecycle {
    private final RelayMessageRepository messages;
    public RelayDeviceLifecycle(RelayMessageRepository messages) { this.messages = messages; }
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onRemoved(DeviceService.DeviceRemoved removed) {
        messages.deleteForDevice(removed.deviceId());
    }
}
