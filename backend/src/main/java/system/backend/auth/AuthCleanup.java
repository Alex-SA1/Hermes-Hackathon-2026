package system.backend.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AuthCleanup {
    private final JdbcTemplate jdbc;

    public AuthCleanup(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelay = 86_400_000)
    public void removeExpiredRecords() {
        jdbc.update("DELETE FROM auth_challenges WHERE expires_at < now() - INTERVAL '1 day'");
        jdbc.update("DELETE FROM auth_sessions WHERE expires_at < now() - INTERVAL '1 day'");
    }
}
