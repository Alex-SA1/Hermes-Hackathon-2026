package system.backend.auth.application;

public class ChromePairingException extends RuntimeException {
    public enum Reason { INVALID, NOT_FOUND, FORBIDDEN, EXPIRED, DENIED }
    private final Reason reason;

    public ChromePairingException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason reason() { return reason; }
}
