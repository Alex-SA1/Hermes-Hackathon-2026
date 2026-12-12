package system.backend.auth.persistence.repository;

import system.backend.auth.persistence.entity.ExternalIdentity;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentity, UUID> {
    Optional<ExternalIdentity> findByProviderAndProviderSubject(String provider, String providerSubject);

    Optional<ExternalIdentity> findFirstByUser_IdAndEmailVerifiedTrueOrderByLastAuthenticatedAtDesc(UUID userId);

    long countByProviderAndProviderSubject(String provider, String providerSubject);

    @Query(value = "SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))", nativeQuery = true)
    Object lockSubject(String key);
}
