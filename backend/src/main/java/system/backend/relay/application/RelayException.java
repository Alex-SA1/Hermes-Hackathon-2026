package system.backend.relay.application;

public class RelayException extends RuntimeException {
    public enum Reason { INVALID, FORBIDDEN, CONFLICT, FULL }
    private final Reason reason;
    public RelayException(Reason reason) { super(reason.name()); this.reason = reason; }
    public Reason reason() { return reason; }
}
