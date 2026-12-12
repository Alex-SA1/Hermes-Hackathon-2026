package system.backend.auth;

public class InvalidGoogleTokenException extends RuntimeException {
    public InvalidGoogleTokenException() {
        super("Invalid or expired Google sign-in");
    }
}
