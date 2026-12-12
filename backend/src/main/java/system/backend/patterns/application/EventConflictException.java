package system.backend.patterns.application;

public class EventConflictException extends RuntimeException {
    public EventConflictException() { super("Event ID already belongs to different event data"); }
}
