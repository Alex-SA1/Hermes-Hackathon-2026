package system.backend.settings.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "user_settings")
public class UserSettings {
    @Id
    @Column(name = "user_id")
    private UUID userId;
    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;
    @Column(name = "bedtime_local")
    private LocalTime bedtimeLocal;
    @Column(name = "work_start_local")
    private LocalTime workStartLocal;
    @Column(name = "work_end_local")
    private LocalTime workEndLocal;
    @Column(name = "work_days_mask")
    private Short workDaysMask;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserSettings() { }

    public UserSettings(UUID userId, ZoneId timeZone) {
        this.userId = userId;
        this.timeZone = timeZone.getId();
        this.updatedAt = Instant.now();
    }

    public UUID getUserId() { return userId; }
    public String getTimeZone() { return timeZone; }
    public LocalTime getBedtimeLocal() { return bedtimeLocal; }
    public LocalTime getWorkStartLocal() { return workStartLocal; }
    public LocalTime getWorkEndLocal() { return workEndLocal; }
    public Short getWorkDaysMask() { return workDaysMask; }

    public void setBedtime(LocalTime bedtimeLocal) {
        this.bedtimeLocal = bedtimeLocal;
        this.updatedAt = Instant.now();
    }

    public void setWorkSchedule(LocalTime start, LocalTime end, Short daysMask) {
        if ((start == null || end == null || daysMask == null) &&
                (start != null || end != null || daysMask != null))
            throw new IllegalArgumentException("Work schedule requires hours and days together");
        if (daysMask != null && (daysMask < 1 || daysMask > 127))
            throw new IllegalArgumentException("Invalid work days mask");
        this.workStartLocal = start;
        this.workEndLocal = end;
        this.workDaysMask = daysMask;
        this.updatedAt = Instant.now();
    }
}
