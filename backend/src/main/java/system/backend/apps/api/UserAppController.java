package system.backend.apps.api;

import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import system.backend.apps.application.UserAppService;

@RestController
@RequestMapping("/api/v1/apps")
public class UserAppController {
    private final UserAppService apps;
    public UserAppController(UserAppService apps) { this.apps = apps; }
    @GetMapping("/{id}")
    public ResponseEntity<UserAppService.AppResponse> get(Authentication authentication, @PathVariable UUID id) {
        var result = apps.get((UUID) authentication.getPrincipal(), id);
        return result == null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }
}
