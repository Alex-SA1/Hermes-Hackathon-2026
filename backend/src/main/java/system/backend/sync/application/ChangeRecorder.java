package system.backend.sync.application;

import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import system.backend.sync.persistence.entity.SyncChange;
import system.backend.sync.persistence.repository.SyncChangeRepository;
import system.backend.sync.persistence.repository.SyncStreamRepository;

@Service
public class ChangeRecorder {
    private final SyncStreamRepository streams;
    private final SyncChangeRepository changes;
    private final ApplicationEventPublisher events;

    public ChangeRecorder(SyncStreamRepository streams, SyncChangeRepository changes, ApplicationEventPublisher events) {
        this.streams = streams;
        this.changes = changes;
        this.events = events;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long record(UUID userId, String resourceType, UUID resourceId, String operation) {
        streams.ensureExists(userId);
        var stream = streams.lockForUser(userId).orElseThrow();
        long sequence = stream.nextSequence();
        changes.save(new SyncChange(userId, sequence, resourceType, resourceId, operation));
        events.publishEvent(new ChangeCommitted(userId, sequence));
        return sequence;
    }

    public record ChangeCommitted(UUID userId, long sequence) { }
}
