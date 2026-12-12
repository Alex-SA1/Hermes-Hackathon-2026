package system.backend.relay.api;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import system.backend.auth.application.AuthService;
import system.backend.auth.application.GoogleIdentity;
import system.backend.auth.application.GoogleTokenVerifier;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "integration", matches = "true")
class RelayControllerIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @MockitoBean GoogleTokenVerifier googleVerifier;

    @Test
    void onlyTargetDeviceFetchesAndAcknowledgesOpaqueMessage() throws Exception {
        String subject = "relay-http-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, null, false, "Friend", null));
        var sender = auth.registerWithGoogle("token", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "Phone"));
        var target = auth.loginWithGoogle("token", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.TABLET, "Tablet"));
        String id = UUID.randomUUID().toString();
        String body = """
                {"id":"%s","recipientDeviceId":"%s","nonce":"%s","ciphertext":"%s"}
                """.formatted(id, target.deviceId(),
                Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[12]),
                Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]));
        mvc.perform(post("/api/v1/relay/messages").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/relay/messages").header("Authorization", "Bearer " + sender.accessToken())
                .contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.duplicate").value(false));
        mvc.perform(get("/api/v1/relay/messages").header("Authorization", "Bearer " + sender.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.messages.length()").value(0));
        mvc.perform(get("/api/v1/relay/messages").header("Authorization", "Bearer " + target.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.messages[0].id").value(id))
                .andExpect(jsonPath("$.messages[0].senderDeviceId").value(sender.deviceId().toString()));
        mvc.perform(post("/api/v1/relay/acknowledgments").header("Authorization", "Bearer " + target.accessToken())
                .contentType("application/json").content("{\"cursor\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.acknowledgedCursor").value(1));
        mvc.perform(get("/api/v1/relay/messages").header("Authorization", "Bearer " + target.accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.messages.length()").value(0));
    }
}
