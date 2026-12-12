package system.backend.patterns.persistence.repository;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PatternEventWriteRepository {
    private final JdbcTemplate jdbc;
    public PatternEventWriteRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public void lockId(UUID id) {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", Object.class, id.toString());
    }
}
