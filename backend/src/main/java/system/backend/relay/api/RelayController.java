package system.backend.relay.api;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import system.backend.relay.application.EnvelopeConflictException;
import system.backend.relay.application.RelayDeviceRequiredException;
import system.backend.relay.application.RelayService;

@RestController
@RequestMapping("/api/v1/relay/envelopes")
public class RelayController {
    private final RelayService relay;
    public RelayController(RelayService relay) { this.relay = relay; }

    @PostMapping
    public ResponseEntity<RelayService.UploadResult> upload(Authentication authentication,
            @RequestHeader("Authorization") String authorization, @RequestBody RelayService.Upload request) {
        var result = relay.upload(userId(authentication), token(authorization), request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping
    public ResponseEntity<RelayService.EnvelopePage> waiting(Authentication authentication,
            @RequestHeader("Authorization") String authorization, @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(relay.waiting(userId(authentication), token(authorization), limit));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> acknowledge(Authentication authentication,
            @RequestHeader("Authorization") String authorization, @PathVariable UUID id) {
        relay.acknowledge(userId(authentication), token(authorization), id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalid(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler({EnvelopeConflictException.class, RelayDeviceRequiredException.class})
    public ResponseEntity<Map<String, String>> conflict(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }

    private static UUID userId(Authentication authentication) { return (UUID) authentication.getPrincipal(); }
    private static String token(String authorization) { return authorization.substring("Bearer ".length()); }
}
