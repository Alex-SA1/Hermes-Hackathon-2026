package system.backend.relay.application;

import java.time.Duration;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import system.backend.relay.persistence.repository.RelayReceiptRepository;

@Component
public class RelayCleanup {
    private final RelayReceiptRepository receipts;
    public RelayCleanup(RelayReceiptRepository receipts) { this.receipts = receipts; }
    @Scheduled(fixedDelay = 86_400_000)
    @Transactional
    public void discardOldDeliveredReceipts() {
        receipts.deleteDeliveredBefore(Instant.now().minus(Duration.ofDays(30)));
    }
}
