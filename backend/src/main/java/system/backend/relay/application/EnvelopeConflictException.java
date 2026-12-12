package system.backend.relay.application;

public class EnvelopeConflictException extends RuntimeException {
    public EnvelopeConflictException() { super("Envelope ID already exists with different data"); }
}
