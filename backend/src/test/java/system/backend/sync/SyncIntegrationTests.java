package system.backend.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import system.backend.apps.domain.AppPlatform;
import system.backend.auth.application.AuthSessionService;
import system.backend.auth.persistence.entity.AppUser;
import system.backend.auth.persistence.repository.AppUserRepository;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.entity.RegisteredDevice;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;
import system.backend.devices.persistence.repository.DevicePushTokenRepository;
import system.backend.devices.application.DeviceService;
import system.backend.patterns.application.EventConflictException;
import system.backend.patterns.application.PatternEventService;
import system.backend.patterns.persistence.repository.PatternEventRepository;
import system.backend.sync.application.SyncService;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "integration", matches = "true")
class SyncIntegrationTests {
    @Autowired AppUserRepository users;
    @Autowired RegisteredDeviceRepository devices;
    @Autowired AuthSessionService sessions;
    @Autowired PatternEventService events;
    @Autowired PatternEventRepository eventRows;
    @Autowired SyncService sync;
    @Autowired MockMvc mvc;
    @Autowired DevicePushTokenRepository pushTokens;
    @Autowired DeviceService deviceService;

    @Test
    @Transactional
    void uploadIsIdempotentAndChangesAreUserScopedAndPaged() {
        UUID userId = UUID.randomUUID();
        UUID otherUser = UUID.randomUUID();
        users.saveAndFlush(new AppUser(userId, "Sync owner"));
        users.saveAndFlush(new AppUser(otherUser, "Other"));
        var device = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.PHONE, "Phone"));
        String token = "0123456789abcdef0123456789abcdef0123456789a";
        sessions.create(userId, device.getId(), token, Instant.now().plusSeconds(3600));
        UUID eventId = UUID.randomUUID();
        var upload = new PatternEventService.Upload(eventId,
                new PatternEventService.AppIdentity(AppPlatform.ANDROID, "com.example.video", "Video"),
                "APP_SWITCHING", Instant.now().minusSeconds(10), (short) 2, "v1", Map.of("count", 3));

        assertTrue(events.upload(userId, token, upload).created());
        assertFalse(events.upload(userId, token, upload).created());
        assertEquals(1, eventRows.findByIdAndUserId(eventId, userId).stream().count());
        assertEquals(0, sync.after(otherUser, 0, 100).changes().size());

        var first = sync.after(userId, 0, 1);
        assertEquals(1, first.changes().size());
        assertEquals("USER_APP", first.changes().getFirst().resourceType());
        assertTrue(first.hasMore());
        var second = sync.after(userId, first.nextCursor(), 1);
        assertEquals("PATTERN_EVENT", second.changes().getFirst().resourceType());
        assertFalse(second.hasMore());
        assertEquals(0, sync.after(userId, second.nextCursor(), 100).changes().size());

        var changed = new PatternEventService.Upload(eventId, upload.app(), "APP_SWITCHING",
                upload.occurredAt(), (short) 3, "v1", upload.evidence());
        assertThrows(EventConflictException.class, () -> events.upload(userId, token, changed));
    }

    @Test
    @Transactional
    void authenticatedHttpUploadExposesOnlyItsOwnChangeStream() throws Exception {
        UUID userId = UUID.randomUUID();
        users.saveAndFlush(new AppUser(userId, "HTTP owner"));
        var device = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.PHONE, "Phone"));
        String token = "a".repeat(43);
        sessions.create(userId, device.getId(), token, Instant.now().plusSeconds(3600));
        UUID eventId = UUID.randomUUID();
        String body = """
                {"id":"%s","app":{"platform":"ANDROID","externalAppId":"com.example.video",
                "displayName":"Video"},"patternCode":"APP_SWITCHING","occurredAt":"2026-12-01T22:30:00Z",
                "severity":2,"ruleVersion":"v1","evidence":{"count":3}}
                """.formatted(eventId);
        mvc.perform(post("/api/v1/pattern-events").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(eventId.toString()));
        mvc.perform(post("/api/v1/pattern-events").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.created").value(false));
        mvc.perform(get("/api/v1/sync/changes?after=0&limit=1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasMore").value(true));
        mvc.perform(get("/api/v1/pattern-events/{id}", eventId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.patternCode").value("APP_SWITCHING"));
        mvc.perform(get("/api/v1/sync/changes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void pushTokenBelongsToCurrentDeviceAndIsRemovedWithIt() throws Exception {
        UUID userId = UUID.randomUUID();
        users.saveAndFlush(new AppUser(userId, "Push owner"));
        var device = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.PHONE, "Phone"));
        String token = UUID.randomUUID().toString().replace("-", "") + "abcdefghijk";
        sessions.create(userId, device.getId(), token, Instant.now().plusSeconds(3600));
        mvc.perform(put("/api/v1/devices/current/push-token")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"token\":\"fcm-test-token\"}"))
                .andExpect(status().isNoContent());
        assertEquals(userId, pushTokens.findById(device.getId()).orElseThrow().getUserId());
        deviceService.remove(userId, device.getId());
        assertTrue(pushTokens.findById(device.getId()).isEmpty());
    }
}
