package system.backend.sync.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.sync.persistence.repository.SyncChangeRepository;

@Service
public class SyncService {
    private final SyncChangeRepository changes;
    public SyncService(SyncChangeRepository changes) { this.changes = changes; }

    @Transactional(readOnly = true)
    public ChangePage after(UUID userId, long cursor, int limit) {
        if (cursor < 0 || limit < 1 || limit > 500) throw new IllegalArgumentException("Invalid sync cursor or limit");
        var rows = changes.findByUserIdAndSequenceGreaterThanOrderBySequenceAsc(userId, cursor, PageRequest.of(0, limit + 1));
        boolean hasMore = rows.size() > limit;
        var page = rows.stream().limit(limit).map(c -> new Change(c.getSequence(), c.getResourceType(),
                c.getResourceId(), c.getOperation(), c.getCreatedAt())).toList();
        long nextCursor = page.isEmpty() ? cursor : page.getLast().sequence();
        return new ChangePage(page, nextCursor, hasMore);
    }

    public record Change(long sequence, String resourceType, UUID resourceId, String operation, Instant createdAt) { }
    public record ChangePage(List<Change> changes, long nextCursor, boolean hasMore) { }
}
