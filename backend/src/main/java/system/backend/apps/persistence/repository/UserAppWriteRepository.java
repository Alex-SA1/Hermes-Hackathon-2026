package system.backend.apps.persistence.repository;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import system.backend.apps.domain.AppPlatform;

@Repository
public class UserAppWriteRepository {
    private final JdbcTemplate jdbc;
    public UserAppWriteRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public void lockIdentity(UUID userId, AppPlatform platform, String externalId) {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", Object.class,
                userId + ":" + platform + ":" + externalId);
    }
}
