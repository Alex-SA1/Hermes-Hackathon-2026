package system.backend.foundation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import system.backend.apps.domain.AppPlatform;
import system.backend.apps.domain.ClassificationSource;
import system.backend.apps.domain.RiskLevel;
import system.backend.apps.persistence.entity.AppClass;
import system.backend.apps.persistence.entity.UserApp;
import system.backend.apps.persistence.repository.AppClassRepository;
import system.backend.apps.persistence.repository.UserAppRepository;
import system.backend.auth.persistence.entity.AppUser;
import system.backend.auth.persistence.repository.AppUserRepository;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.entity.RegisteredDevice;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;
import system.backend.patterns.domain.PatternAppRole;
import system.backend.patterns.persistence.entity.PatternEvent;
import system.backend.patterns.persistence.entity.PatternEventApp;
import system.backend.patterns.persistence.repository.PatternEventAppRepository;
import system.backend.patterns.persistence.repository.PatternEventRepository;
import system.backend.reflection.persistence.entity.CheckIn;
import system.backend.reflection.persistence.entity.JournalEntry;
import system.backend.reflection.persistence.repository.CheckInRepository;
import system.backend.reflection.persistence.repository.JournalEntryRepository;
import system.backend.settings.persistence.entity.UserSettings;
import system.backend.settings.persistence.repository.UserSettingsRepository;

@SpringBootTest
@EnabledIfSystemProperty(named = "integration", matches = "true")
class WellbeingFoundationDatabaseTests {
    @Autowired EntityManager entityManager;
    @Autowired AppUserRepository users;
    @Autowired RegisteredDeviceRepository devices;
    @Autowired UserAppRepository apps;
    @Autowired AppClassRepository classes;
    @Autowired PatternEventRepository events;
    @Autowired PatternEventAppRepository relatedApps;
    @Autowired CheckInRepository checkIns;
    @Autowired JournalEntryRepository journals;
    @Autowired UserSettingsRepository settings;

    @Test
    @Transactional
    void storesTheFoundationModelWithStableUserScopedReferences() {
        UUID userId = UUID.randomUUID();
        users.saveAndFlush(new AppUser(userId, "Alex"));
        var device = devices.saveAndFlush(new RegisteredDevice(userId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.PHONE, "Test phone"));
        var app = apps.saveAndFlush(new UserApp(UUID.randomUUID(), userId, AppPlatform.ANDROID,
                "com.example.video", "Video app"));
        var otherApp = apps.saveAndFlush(new UserApp(UUID.randomUUID(), userId, AppPlatform.ANDROID,
                "com.example.social", "Social app"));
        classes.save(new AppClass(app.getId(), userId, RiskLevel.HIGH,
                "SHORT_VIDEO", ClassificationSource.USER));

        UUID eventId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-01T22:30:00Z");
        events.saveAndFlush(new PatternEvent(eventId, userId, device.getId(), app.getId(),
                "APP_SWITCHING", occurredAt, (short) 1, "baseline-v1", Map.of("switchCount", 8)));
        relatedApps.save(new PatternEventApp(UUID.randomUUID(), userId, eventId, otherApp.getId(),
                PatternAppRole.RELATED));

        UUID checkInId = UUID.randomUUID();
        checkIns.save(new CheckIn(checkInId, userId, device.getId(), eventId,
                "WHY_OPENED", "ALONE", "RESTLESS", "I was bored", occurredAt, true));
        UUID journalId = UUID.randomUUID();
        journals.save(new JournalEntry(journalId, userId, device.getId(), LocalDate.of(2026, 12, 1),
                "Evening", "I went for a walk instead", true));
        var userSettings = new UserSettings(userId, ZoneId.of("Europe/Bucharest"));
        userSettings.setBedtime(LocalTime.of(23, 0));
        userSettings.setWorkSchedule(LocalTime.of(9, 0), LocalTime.of(17, 0), (short) 31);
        settings.save(userSettings);

        entityManager.flush();
        entityManager.clear();

        assertEquals(RiskLevel.HIGH, classes.findById(app.getId()).orElseThrow().getRiskLevel());
        assertEquals(8, ((Number) events.findById(eventId).orElseThrow()
                .getEvidence().get("switchCount")).intValue());
        assertEquals(PatternAppRole.RELATED,
                relatedApps.findByPatternEventIdAndUserId(eventId, userId).getFirst().getRole());
        assertEquals(eventId, checkIns.findByIdAndUserId(checkInId, userId).orElseThrow().getPatternEventId());
        assertTrue(journals.findByIdAndUserId(journalId, userId).orElseThrow().isPrivateEntry());
        assertEquals("Europe/Bucharest", settings.findById(userId).orElseThrow().getTimeZone());
    }

    @Test
    @Transactional
    void rejectsAnEventThatReferencesAnotherUsersDevice() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        users.saveAndFlush(new AppUser(ownerId, "Owner"));
        users.saveAndFlush(new AppUser(otherId, "Other"));
        var otherDevice = devices.saveAndFlush(new RegisteredDevice(otherId, UUID.randomUUID(),
                DevicePlatform.ANDROID, DeviceType.PHONE, "Other phone"));
        var ownerApp = apps.saveAndFlush(new UserApp(UUID.randomUUID(), ownerId,
                AppPlatform.ANDROID, "com.example.owner", "Owner app"));

        assertThrows(DataIntegrityViolationException.class, () -> events.saveAndFlush(
                new PatternEvent(UUID.randomUUID(), ownerId, otherDevice.getId(), ownerApp.getId(),
                        "CHECK_AND_CLOSE", Instant.now(), (short) 1, "baseline-v1", Map.of())));
    }
}
