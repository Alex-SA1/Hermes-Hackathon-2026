package system.backend.auth.api;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import system.backend.auth.application.AuthService;
import system.backend.auth.application.GoogleChromeVerifier;
import system.backend.auth.application.GoogleIdentity;
import system.backend.auth.application.GoogleTokenVerifier;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.auth.PairingTestKeys;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "integration", matches = "true")
class ChromePairingControllerIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @Autowired tools.jackson.databind.json.JsonMapper jsonMapper;
    @MockitoBean GoogleTokenVerifier googleVerifier;
    @MockitoBean GoogleChromeVerifier chromeVerifier;

    @Test
    void publicStartAndPollingNeedAndroidApprovalBeforeAChromeSessionExists() throws Exception {
        String subject = "pairing-http-" + UUID.randomUUID();
        when(googleVerifier.verify(anyString(), anyString())).thenReturn(
                new GoogleIdentity(subject, null, false, "Friend", null));
        when(chromeVerifier.subject(anyString())).thenReturn(subject);
        var phone = auth.registerWithGoogle("android-token", auth.createChallenge().nonce(),
                new DeviceRegistration(UUID.randomUUID(), DevicePlatform.ANDROID, DeviceType.PHONE, "Phone"));
        String start = mvc.perform(post("/api/v1/auth/chrome/pairings")
                .contentType("application/json")
                .content("""
                        {"googleAccessToken":"google-token","installationId":"%s","displayName":"Chrome","browserPublicKey":"%s"}
                        """.formatted(UUID.randomUUID(), PairingTestKeys.publicKey())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationCode").isString())
                .andReturn().getResponse().getContentAsString();
        var json = jsonMapper.readTree(start);
        String id = json.get("pairingId").asString();
        String secret = json.get("requestToken").asString();

        mvc.perform(post("/api/v1/auth/chrome/pairings/{id}/complete", id)
                .contentType("application/json").content("{\"requestToken\":\"" + secret + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(get("/api/v1/devices/chrome-pairings"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/devices/chrome-pairings")
                .header("Authorization", "Bearer " + phone.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pairings[0].id").value(id));
        mvc.perform(post("/api/v1/devices/chrome-pairings/{id}/approve", id)
                .header("Authorization", "Bearer " + phone.accessToken())
                .contentType("application/json").content("{\"keyEnvelope\":\"encrypted-key-envelope-placeholder-for-test\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/chrome/pairings/{id}/complete", id)
                .contentType("application/json").content("{\"requestToken\":\"" + secret + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.session.deviceId").isString())
                .andExpect(jsonPath("$.session.accessToken").isString());
    }
}
