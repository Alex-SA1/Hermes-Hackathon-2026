package system.backend.auth.application;

import system.backend.auth.persistence.repository.AuthChallengeRepository;
import system.backend.auth.persistence.repository.AuthSessionRepository;
import system.backend.auth.persistence.repository.ChromePairingRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;

@Component
public class AuthCleanup {
    private final AuthChallengeRepository challenges;
    private final AuthSessionRepository sessions;
    private final ChromePairingRepository pairings;

    public AuthCleanup(AuthChallengeRepository challenges, AuthSessionRepository sessions,
                       ChromePairingRepository pairings) {
        this.challenges = challenges;
        this.sessions = sessions;
        this.pairings = pairings;
    }

    @Scheduled(fixedDelay = 86_400_000)
    @Transactional
    public void removeExpiredRecords() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(1));
        challenges.deleteExpiredBefore(cutoff);
        sessions.deleteExpiredBefore(cutoff);
        pairings.deleteByExpiresAtBefore(cutoff);
    }
}
