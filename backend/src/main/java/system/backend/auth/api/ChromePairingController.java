package system.backend.auth.api;

import java.util.List;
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
import system.backend.auth.application.AuthUnavailableException;
import system.backend.auth.application.ChromePairingException;
import system.backend.auth.application.ChromePairingService;
import system.backend.auth.application.InvalidGoogleTokenException;

@RestController
@RequestMapping("/api/v1")
public class ChromePairingController {
    private final ChromePairingService pairings;
    public ChromePairingController(ChromePairingService pairings) { this.pairings = pairings; }

    @PostMapping("/auth/chrome/pairings")
    public ResponseEntity<ChromePairingService.PairingStarted> start(@RequestBody StartRequest request) {
        var result = pairings.start(request.googleAccessToken(), request.installationId(),
                request.displayName(), request.browserPublicKey());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(result);
    }

    @PostMapping("/auth/chrome/pairings/{id}/complete")
    public ResponseEntity<ChromePairingService.Completion> complete(@PathVariable UUID id,
            @RequestBody CompleteRequest request) {
        var result = pairings.complete(id, request.requestToken());
        return ResponseEntity.status("PENDING".equals(result.status()) ? HttpStatus.ACCEPTED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/devices/chrome-pairings")
    public ResponseEntity<PendingList> pending(Authentication authentication,
            @RequestHeader("Authorization") String authorization) {
        var result = pairings.pending((UUID) authentication.getPrincipal(), authorization.substring(7));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new PendingList(result));
    }

    @PostMapping("/devices/chrome-pairings/{id}/approve")
    public ResponseEntity<Void> approve(Authentication authentication,
            @RequestHeader("Authorization") String authorization, @PathVariable UUID id,
            @RequestBody ApproveRequest request) {
        pairings.decide((UUID) authentication.getPrincipal(), authorization.substring(7), id, true, request.keyEnvelope());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/devices/chrome-pairings/{id}/deny")
    public ResponseEntity<Void> deny(Authentication authentication,
            @RequestHeader("Authorization") String authorization, @PathVariable UUID id) {
        pairings.decide((UUID) authentication.getPrincipal(), authorization.substring(7), id, false, null);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(ChromePairingException.class)
    public ResponseEntity<Map<String, String>> pairingError(ChromePairingException ex) {
        var status = switch (ex.reason()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case FORBIDDEN, DENIED -> HttpStatus.FORBIDDEN;
            case EXPIRED -> HttpStatus.GONE;
        };
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(Map.of("error", ex.reason().name().toLowerCase(java.util.Locale.ROOT)));
    }

    @ExceptionHandler(InvalidGoogleTokenException.class)
    public ResponseEntity<Map<String, String>> invalidGoogle() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Google sign-in is invalid or not registered"));
    }

    @ExceptionHandler(AuthUnavailableException.class)
    public ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "Google sign-in is unavailable"));
    }

    public record StartRequest(String googleAccessToken, UUID installationId, String displayName, String browserPublicKey) { }
    public record CompleteRequest(String requestToken) { }
    public record ApproveRequest(String keyEnvelope) { }
    public record PendingList(List<ChromePairingService.PendingPairing> pairings) { }
}
