package system.backend.patterns.api;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import system.backend.patterns.application.EventConflictException;
import system.backend.patterns.application.EventDeviceRequiredException;
import system.backend.patterns.application.PatternEventService;

@RestController
@RequestMapping("/api/v1/pattern-events")
public class PatternEventController {
    private final PatternEventService events;
    public PatternEventController(PatternEventService events) { this.events = events; }

    @PostMapping
    public ResponseEntity<PatternEventService.UploadResult> upload(Authentication authentication,
            @RequestHeader("Authorization") String authorization, @RequestBody PatternEventService.Upload request) {
        var result = events.upload((UUID) authentication.getPrincipal(), authorization.substring(7), request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PatternEventService.EventResponse> get(Authentication authentication, @PathVariable UUID id) {
        var result = events.get((UUID) authentication.getPrincipal(), id);
        return result == null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalid(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
    @ExceptionHandler(EventDeviceRequiredException.class)
    public ResponseEntity<Map<String, String>> missingDevice(EventDeviceRequiredException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }
    @ExceptionHandler(EventConflictException.class)
    public ResponseEntity<Map<String, String>> conflict(EventConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }
}
