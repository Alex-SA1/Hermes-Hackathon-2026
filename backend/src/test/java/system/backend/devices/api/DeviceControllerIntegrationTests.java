package system.backend.devices.api;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.application.AuthService;
import system.backend.auth.application.GoogleIdentity;
import system.backend.auth.application.GoogleTokenVerifier;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "integration", matches = "true")
class DeviceControllerIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @MockitoBean GoogleTokenVerifier googleVerifier;

    @Test
    @Transactional
    void onlyOwnedDevicesCanBeListedOrRemovedAndRemovalRevokesTheSession() throws Exception {
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity("device-api-test-" + UUID.randomUUID(), "person@example.com", true, "Alex", null));
        var descriptor = new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID,
                DeviceType.PHONE, "Test phone");
        var session = auth.registerWithGoogle("test-token", auth.createChallenge().nonce(), descriptor);
        String bearer = "Bearer " + session.accessToken();

        mvc.perform(get("/api/v1/devices").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devices.length()").value(1))
                .andExpect(jsonPath("$.devices[0].id").value(session.deviceId().toString()))
                .andExpect(jsonPath("$.devices[0].current").value(true));

        mvc.perform(put("/api/v1/devices/current").header("Authorization", bearer)
                        .contentType("application/json")
                        .content("""
                                {"installationId":"%s","platform":"ANDROID",
                                 "deviceType":"PHONE","displayName":"Renamed phone"}
                                """.formatted(descriptor.installationId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Renamed phone"));

        mvc.perform(put("/api/v1/devices/current").header("Authorization", bearer)
                        .contentType("application/json")
                        .content("""
                                {"installationId":"%s","platform":"ANDROID",
                                 "deviceType":"PHONE","displayName":"Another installation"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/v1/devices/{id}", UUID.randomUUID())
                        .header("Authorization", bearer))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/devices/{id}", session.deviceId())
                        .header("Authorization", bearer))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/devices").header("Authorization", bearer))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void oneAccountCannotRemoveAnotherAccountsDevice() throws Exception {
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity("owner-" + UUID.randomUUID(), null, false, "Owner", null),
                new GoogleIdentity("other-" + UUID.randomUUID(), null, false, "Other", null));
        var android = new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID,
                DeviceType.TABLET, "Owner tablet");
        var extension = new DeviceRegistration(UUID.randomUUID(), DevicePlatform.CHROME_EXTENSION,
                DeviceType.BROWSER_EXTENSION, "Work browser");
        var owner = auth.registerWithGoogle("test-token", auth.createChallenge().nonce(), android);
        var other = auth.registerWithGoogle("test-token", auth.createChallenge().nonce(), extension);

        mvc.perform(delete("/api/v1/devices/{id}", owner.deviceId())
                        .header("Authorization", "Bearer " + other.accessToken()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/devices")
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devices[0].id").value(owner.deviceId().toString()));
    }
}
