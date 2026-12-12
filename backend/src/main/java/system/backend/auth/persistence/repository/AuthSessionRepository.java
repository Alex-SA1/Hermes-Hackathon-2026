package system.backend.auth.persistence.repository;

import system.backend.auth.persistence.entity.AuthSession;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {
    Optional<AuthSession> findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(String tokenHash, Instant now);

    @Modifying
    @Query("UPDATE AuthSession s SET s.revokedAt = CURRENT_TIMESTAMP " +
            "WHERE s.tokenHash = :hash AND s.revokedAt IS NULL")
    int revoke(@Param("hash") String hash);

    @Modifying
    @Query("DELETE FROM AuthSession s WHERE s.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
