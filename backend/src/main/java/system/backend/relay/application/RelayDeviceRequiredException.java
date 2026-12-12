package system.backend.relay.application;

public class RelayDeviceRequiredException extends RuntimeException {
    public RelayDeviceRequiredException() { super("Register this device before using the relay"); }
}
