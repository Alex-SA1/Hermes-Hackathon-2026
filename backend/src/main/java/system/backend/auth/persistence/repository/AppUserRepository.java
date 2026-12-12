package system.backend.auth.persistence.repository;

import system.backend.auth.persistence.entity.AppUser;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> { }
