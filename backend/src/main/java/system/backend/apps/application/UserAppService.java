package system.backend.apps.application;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.apps.domain.AppPlatform;
import system.backend.apps.persistence.repository.UserAppRepository;

@Service
public class UserAppService {
    private final UserAppRepository apps;
    public UserAppService(UserAppRepository apps) { this.apps = apps; }
    @Transactional(readOnly = true)
    public AppResponse get(UUID userId, UUID id) {
        return apps.findByIdAndUserId(id, userId).map(app -> new AppResponse(app.getId(), app.getPlatform(),
                app.getExternalAppId(), app.getDisplayName(), app.getArchivedAt() != null)).orElse(null);
    }
    public record AppResponse(UUID id, AppPlatform platform, String externalAppId, String displayName, boolean archived) { }
}
