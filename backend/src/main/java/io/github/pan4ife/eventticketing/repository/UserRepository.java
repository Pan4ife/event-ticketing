package io.github.pan4ife.eventticketing.repository;

import io.github.pan4ife.eventticketing.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmail(String email);
}
