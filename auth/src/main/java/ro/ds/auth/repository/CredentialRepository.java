package ro.ds.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.ds.auth.model.Credential;

import java.util.Optional;

public interface CredentialRepository extends JpaRepository<Credential, Long> {
    Optional<Credential> findByUsername(String username);
    Optional<Credential> findByUserId(Long userId);
    boolean existsByUsername(String username);
}