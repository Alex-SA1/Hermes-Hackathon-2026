package system.backend.auth.api;

import system.backend.auth.application.AuthService;
import system.backend.auth.application.AuthUnavailableException;
import system.backend.auth.application.InvalidGoogleTokenException;
import system.backend.devices.application.DeviceRegistration;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/google/challenges")
    public ResponseEntity<AuthService.ChallengeResponse> challenge() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.createChallenge());
    }

    @PostMapping("/auth/google")
    public ResponseEntity<AuthService.AuthResponse> google(@RequestBody GoogleRequest request) {
        validateGoogleRequest(request);
        var result = auth.registerWithGoogle(request.idToken(), request.nonce(), request.device());
        return ResponseEntity.status(result.newUser() ? HttpStatus.CREATED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    @PostMapping("/auth/google/login")
    public ResponseEntity<AuthService.AuthResponse> googleLogin(@RequestBody GoogleRequest request) {
        validateGoogleRequest(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(auth.loginWithGoogle(request.idToken(), request.nonce(), request.device()));
    }

    private void validateGoogleRequest(GoogleRequest request) {
        if (request.idToken() == null || request.idToken().isBlank()
                || request.nonce() == null || request.nonce().isBlank()
                || request.idToken().length() > 10000 || request.nonce().length() > 200) {
            throw new InvalidGoogleTokenException();
        }
    }

    @GetMapping("/users/me")
    public AuthService.UserResponse me(Authentication authentication) {
        return auth.user((UUID) authentication.getPrincipal());
    }

    @DeleteMapping("/auth/sessions/current")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String authorization) {
        auth.revokeSession(authorization.substring(7));
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(InvalidGoogleTokenException.class)
    public ResponseEntity<Map<String, String>> invalidToken(InvalidGoogleTokenException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(AuthUnavailableException.class)
    public ResponseEntity<Map<String, String>> unavailable(AuthUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", ex.getMessage()));
    }

    public record GoogleRequest(String idToken, String nonce, DeviceRegistration device) { }
}
