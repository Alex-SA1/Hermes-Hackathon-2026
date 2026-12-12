package system.backend.devices.api;

import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.application.DeviceService;

@RestController
@RequestMapping("/api/v1/devices")
public class DeviceController {
    private final DeviceService devices;

    public DeviceController(DeviceService devices) { this.devices = devices; }

    @GetMapping
    public ResponseEntity<DeviceListResponse> list(
            Authentication authentication, @RequestHeader("Authorization") String authorization) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new DeviceListResponse(devices.list((UUID) authentication.getPrincipal(), authorization.substring(7))));
    }

    @PutMapping("/current")
    public ResponseEntity<DeviceService.DeviceResponse> registerCurrent(
            Authentication authentication, @RequestHeader("Authorization") String authorization,
            @RequestBody DeviceRegistration request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(devices.registerCurrent((UUID) authentication.getPrincipal(),
                        authorization.substring(7), request));
    }

    @DeleteMapping("/{deviceId}")
    public ResponseEntity<Void> remove(Authentication authentication, @PathVariable UUID deviceId) {
        devices.remove((UUID) authentication.getPrincipal(), deviceId);
        return ResponseEntity.noContent().build();
    }

    public record DeviceListResponse(java.util.List<DeviceService.DeviceResponse> devices) { }
}
