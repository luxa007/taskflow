package com.taskflow.user.service;

import com.taskflow.user.UserModuleApi;
import com.taskflow.user.domain.Role;
import com.taskflow.user.domain.User;
import com.taskflow.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Implements both the internal service surface (used by user.web) and the
 * cross-module UserModuleApi contract (used by workspace, notification).
 * Keeping both in one class is fine while extraction hasn't happened yet —
 * when it does, UserModuleApi gets a REST-client implementation instead.
 */
@Service
public class UserService implements UserModuleApi {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User register(String email, String rawPassword, String fullName, Role role) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered: " + email);
        }
        User user = new User(email, passwordEncoder.encode(rawPassword), fullName, role);
        return userRepository.save(user);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    // --- UserModuleApi (public, cross-module contract) ---

    @Override
    public boolean userExists(Long userId) {
        return userRepository.existsById(userId);
    }

    @Override
    public Optional<UserSummary> findUserSummary(Long userId) {
        return userRepository.findById(userId)
                .map(u -> new UserSummary(u.getId(), u.getEmail(), u.getFullName(), u.getRole()));
    }
}
