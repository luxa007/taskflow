package com.taskflow.user.repository;

import com.taskflow.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// package-private-in-spirit: only UserService should depend on this outside the module
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
