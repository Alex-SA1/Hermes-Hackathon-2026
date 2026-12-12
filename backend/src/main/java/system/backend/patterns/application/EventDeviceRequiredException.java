package system.backend.patterns.application;

public class EventDeviceRequiredException extends RuntimeException {
    public EventDeviceRequiredException() { super("Register this device before uploading events"); }
}
