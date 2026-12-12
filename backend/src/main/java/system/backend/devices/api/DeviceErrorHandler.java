package system.backend.devices.api;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import system.backend.devices.application.DeviceNotFoundException;
import system.backend.devices.application.InvalidDeviceException;

@RestControllerAdvice
public class DeviceErrorHandler {
    @ExceptionHandler(InvalidDeviceException.class)
    public ResponseEntity<Map<String, String>> invalid(InvalidDeviceException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(DeviceNotFoundException.class)
    public ResponseEntity<Map<String, String>> missing(DeviceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Device not found"));
    }
}
