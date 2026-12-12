package system.backend.auth.persistence.repository;

import system.backend.auth.persistence.entity.AuthChallenge;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthChallengeRepository extends JpaRepository<AuthChallenge, String> {
    @Modifying
    @Query("UPDATE AuthChallenge c SET c.consumedAt = CURRENT_TIMESTAMP " +
            "WHERE c.nonceHash = :hash AND c.consumedAt IS NULL AND c.expiresAt > CURRENT_TIMESTAMP")
    int consume(@Param("hash") String hash);

    @Modifying
    @Query("DELETE FROM AuthChallenge c WHERE c.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
