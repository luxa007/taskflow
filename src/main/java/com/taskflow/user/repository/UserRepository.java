package com.taskflow.user.repository;

import com.taskflow.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

// Only UserService should depend on this outside the web layer of the same module.
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByIdIn(Collection<Long> ids);

    List<User> findTop10ByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCaseOrderByFullNameAsc(
            String emailPart, String namePart);
}
