package system.backend.settings.persistence.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.settings.persistence.entity.UserSettings;

public interface UserSettingsRepository extends JpaRepository<UserSettings, UUID> { }
