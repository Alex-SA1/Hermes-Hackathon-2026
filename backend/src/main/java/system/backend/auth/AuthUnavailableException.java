package system.backend.auth;

public class AuthUnavailableException extends RuntimeException {
    public AuthUnavailableException(String message) {
        super(message);
    }
}
