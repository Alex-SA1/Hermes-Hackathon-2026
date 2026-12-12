package system.backend.relay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.application.AuthSessionService;
import system.backend.auth.persistence.entity.AppUser;
import system.backend.auth.persistence.repository.AppUserRepository;
import system.backend.devices.application.DeviceNotFoundException;
import system.backend.devices.application.DeviceService;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.entity.RegisteredDevice;
import system.backend.devices.persistence.repository.DevicePushTokenRepository;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;
import system.backend.relay.application.EnvelopeConflictException;
import system.backend.relay.application.RelayService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfSystemProperty(named = "integration", matches = "true")
class RelayIntegrationTests {
    @Autowired AppUserRepository users;
    @Autowired RegisteredDeviceRepository devices;
    @Autowired AuthSessionService sessions;
    @Autowired DeviceService deviceService;
    @Autowired DevicePushTokenRepository pushTokens;
    @Autowired RelayService relay;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private Device phone;
    private Device browser;
    private Device strangersPhone;

    private record Device(UUID userId, UUID id, String token) { }

    @BeforeEach
    void twoDevicesAndAStranger() {
        UUID owner = newUser("Owner");
        phone = newDevice(owner, DevicePlatform.ANDROID, DeviceType.PHONE);
        browser = newDevice(owner, DevicePlatform.CHROME_EXTENSION, DeviceType.BROWSER_EXTENSION);
        strangersPhone = newDevice(newUser("Stranger"), DevicePlatform.ANDROID, DeviceType.PHONE);
    }

    private UUID newUser(String name) {
        UUID id = UUID.randomUUID();
        users.saveAndFlush(new AppUser(id, name));
        return id;
    }

    private Device newDevice(UUID userId, DevicePlatform platform, DeviceType type) {
        var device = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(), platform, type, "Device"));
        String token = UUID.randomUUID().toString().replace("-", "") + "abcdefghijk";
        sessions.create(userId, device.getId(), token, Instant.now().plusSeconds(3600));
        return new Device(userId, device.getId(), token);
    }

    private boolean send(Device from, Device to, UUID id, String ciphertext) {
        return relay.upload(from.userId(), from.token(),
                new RelayService.Upload(id, to.id(), ciphertext.getBytes())).created();
    }

    private RelayService.EnvelopePage waitingFor(Device device, int limit) {
        return relay.waiting(device.userId(), device.token(), limit);
    }

    @Test
    void envelopesArriveInOrderAndDisappearOnceAcknowledged() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertTrue(send(browser, phone, first, "one"));
        assertTrue(send(browser, phone, second, "two"));

        var page = waitingFor(phone, 1);
        assertEquals(first, page.envelopes().getFirst().id());
        assertEquals(browser.id(), page.envelopes().getFirst().senderDeviceId());
        assertArrayEquals("one".getBytes(), page.envelopes().getFirst().payload());
        assertTrue(page.hasMore());

        relay.acknowledge(phone.userId(), phone.token(), first);
        relay.acknowledge(phone.userId(), phone.token(), first);
        var rest = waitingFor(phone, 50);
        assertEquals(List.of(second), rest.envelopes().stream().map(RelayService.EnvelopeResponse::id).toList());
        assertFalse(rest.hasMore());
    }

    @Test
    void retryingIsSafeButAnIdCannotBeReused() {
        UUID id = UUID.randomUUID();
        assertTrue(send(browser, phone, id, "same"));
        assertFalse(send(browser, phone, id, "same"));
        assertEquals(1, waitingFor(phone, 50).envelopes().size());
        assertThrows(EnvelopeConflictException.class, () -> send(browser, phone, id, "different"));
    }

    @Test
    void onlyTheTargetDeviceCanReadOrAcknowledge() {
        UUID id = UUID.randomUUID();
        send(browser, phone, id, "secret");
        relay.acknowledge(browser.userId(), browser.token(), id);
        relay.acknowledge(strangersPhone.userId(), strangersPhone.token(), id);

        assertTrue(waitingFor(browser, 50).envelopes().isEmpty());
        assertTrue(waitingFor(strangersPhone, 50).envelopes().isEmpty());
        assertEquals(1, waitingFor(phone, 50).envelopes().size());
    }

    @Test
    void envelopesCannotGoToAStrangerTheSenderOrARemovedDevice() {
        assertThrows(DeviceNotFoundException.class, () -> send(browser, strangersPhone, UUID.randomUUID(), "x"));
        assertThrows(IllegalArgumentException.class, () -> send(browser, browser, UUID.randomUUID(), "x"));
        deviceService.remove(phone.userId(), phone.id());
        assertThrows(DeviceNotFoundException.class, () -> send(browser, phone, UUID.randomUUID(), "x"));
    }

    @Test
    void removingADeviceDropsItsEnvelopes() {
        send(browser, phone, UUID.randomUUID(), "x");
        deviceService.remove(phone.userId(), phone.id());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM relay_envelopes WHERE target_device_id = ?",
                Integer.class, phone.id()));
    }

    @Test
    void undeliveredEnvelopesExpire() {
        UUID old = UUID.randomUUID();
        UUID recent = UUID.randomUUID();
        send(browser, phone, old, "x");
        send(browser, phone, recent, "x");
        jdbc.update("UPDATE relay_envelopes SET created_at = now() - interval '31 days' WHERE id = ?", old);
        relay.removeUndelivered();
        assertEquals(List.of(recent),
                waitingFor(phone, 50).envelopes().stream().map(RelayService.EnvelopeResponse::id).toList());
    }

    @Test
    void httpApiNeedsASessionAndChecksSizes() throws Exception {
        String path = "/api/v1/relay/envelopes";
        String template = "{\"id\":\"%s\",\"targetDeviceId\":\"%s\",\"payload\":\"%s\"}";
        UUID id = UUID.randomUUID();
        String valid = template.formatted(id, phone.id(), "AQID");
        String tooBig = template.formatted(UUID.randomUUID(), phone.id(),
                Base64.getEncoder().encodeToString(new byte[64 * 1024 + 1]));
        String browserBearer = "Bearer " + browser.token();
        String phoneBearer = "Bearer " + phone.token();

        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", browserBearer).contentType("application/json").content(valid))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.created").value(true));
        mvc.perform(post(path).header("Authorization", browserBearer).contentType("application/json").content(valid))
                .andExpect(status().isOk()).andExpect(jsonPath("$.created").value(false));
        mvc.perform(post(path).header("Authorization", browserBearer).contentType("application/json").content(tooBig))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).header("Authorization", phoneBearer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.envelopes[0].payload").value("AQID"))
                .andExpect(jsonPath("$.hasMore").value(false));
        mvc.perform(get(path + "?limit=0").header("Authorization", phoneBearer)).andExpect(status().isBadRequest());
        mvc.perform(delete(path + "/{id}", id).header("Authorization", phoneBearer)).andExpect(status().isNoContent());
    }

    @Test
    void pushTokenBelongsToCurrentDeviceAndIsRemovedWithIt() throws Exception {
        mvc.perform(put("/api/v1/devices/current/push-token").header("Authorization", "Bearer " + phone.token())
                        .contentType("application/json").content("{\"token\":\"fcm-test-token\"}"))
                .andExpect(status().isNoContent());
        assertEquals(phone.userId(), pushTokens.findById(phone.id()).orElseThrow().getUserId());
        deviceService.remove(phone.userId(), phone.id());
        assertTrue(pushTokens.findById(phone.id()).isEmpty());
    }

    @Test
    void noReadableUserDataTablesAreLeft() {
        var tables = jdbc.queryForList("SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history' ORDER BY table_name", String.class);
        assertEquals(List.of("app_users", "auth_challenges", "auth_sessions", "device_push_tokens",
                "external_identities", "registered_devices", "relay_envelopes"), tables);
    }
}
