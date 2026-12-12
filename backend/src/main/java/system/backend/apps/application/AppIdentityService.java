package system.backend.apps.application;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import system.backend.apps.domain.AppPlatform;
import system.backend.apps.persistence.entity.UserApp;
import system.backend.apps.persistence.repository.UserAppRepository;
import system.backend.apps.persistence.repository.UserAppWriteRepository;
import system.backend.sync.application.ChangeRecorder;

@Service
public class AppIdentityService {
    private final UserAppRepository apps;
    private final UserAppWriteRepository writes;
    private final ChangeRecorder changes;
    public AppIdentityService(UserAppRepository apps, UserAppWriteRepository writes, ChangeRecorder changes) {
        this.apps = apps;
        this.writes = writes;
        this.changes = changes;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UserApp resolve(UUID userId, AppPlatform platform, String externalId, String displayName) {
        if (platform == null || externalId == null || externalId.isBlank() || externalId.length() > 255
                || displayName == null || displayName.isBlank() || displayName.length() > 200)
            throw new IllegalArgumentException("Invalid app identity");
        String identity = externalId.strip();
        writes.lockIdentity(userId, platform, identity);
        return apps.findByUserIdAndPlatformAndExternalAppId(userId, platform, identity).orElseGet(() -> {
            var created = apps.saveAndFlush(new UserApp(UUID.randomUUID(), userId, platform, identity, displayName.strip()));
            changes.record(userId, "USER_APP", created.getId(), "UPSERT");
            return created;
        });
    }
}
