package system.backend.relay.api;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import system.backend.relay.application.RelayException;
import system.backend.relay.application.RelayService;

@RestController
@RequestMapping("/api/v1/relay")
public class RelayController {
    private final RelayService relay;
    public RelayController(RelayService relay) { this.relay = relay; }

    @PostMapping("/messages")
    public ResponseEntity<RelayService.UploadResult> upload(Authentication auth,
            @RequestHeader("Authorization") String authorization, @RequestBody RelayService.UploadRequest body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(relay.upload((UUID) auth.getPrincipal(), authorization.substring(7), body));
    }

    @GetMapping("/messages")
    public ResponseEntity<RelayService.MessagePage> fetch(Authentication auth,
            @RequestHeader("Authorization") String authorization,
            @RequestParam(defaultValue = "0") long after, @RequestParam(defaultValue = "100") int limit) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(relay.fetch((UUID) auth.getPrincipal(), authorization.substring(7), after, limit));
    }

    @PostMapping("/acknowledgments")
    public ResponseEntity<Map<String, Long>> acknowledge(Authentication auth,
            @RequestHeader("Authorization") String authorization, @RequestBody AcknowledgeRequest body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("acknowledgedCursor", relay.acknowledge((UUID) auth.getPrincipal(),
                        authorization.substring(7), body.cursor())));
    }

    @ExceptionHandler(RelayException.class)
    public ResponseEntity<Map<String, String>> relayError(RelayException ex) {
        HttpStatus status = switch (ex.reason()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case CONFLICT -> HttpStatus.CONFLICT;
            case FULL -> HttpStatus.TOO_MANY_REQUESTS;
        };
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(Map.of("error", ex.reason().name().toLowerCase(java.util.Locale.ROOT)));
    }

    public record AcknowledgeRequest(long cursor) { }
}
