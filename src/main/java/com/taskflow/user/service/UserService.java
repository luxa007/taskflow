package com.taskflow.user.service;

import com.taskflow.shared.errors.ConflictException;
import com.taskflow.shared.errors.NotFoundException;
import com.taskflow.shared.errors.UnauthorizedException;
import com.taskflow.user.UserModuleApi;
import com.taskflow.user.domain.Role;
import com.taskflow.user.domain.User;
import com.taskflow.user.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Implements both the internal service surface (used by user.web) and the cross-module
 * UserModuleApi contract (used by workspace). When Identity is ever extracted, UserModuleApi gets
 * a REST-client implementation instead.
 *
 * Rules: emails are stored trimmed and lower-case, so uniqueness is case-insensitive; only an
 * admin can create privileged accounts; public registration always creates an EMPLOYEE.
 */
@Service
public class UserService implements UserModuleApi {

    private static final int SEARCH_MIN_LENGTH = 2;
    private static final int MAX_NAME_LOOKUP = 100;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    // Compared against when the email is unknown, so a login attempt takes about the same time
    // whether or not the account exists.
    private final String dummyPasswordHash;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // ----------------------------------------------------------------- accounts

    /** Public self-registration. Always an EMPLOYEE, whatever the client asked for. */
    @Transactional
    public User register(String email, String rawPassword, String fullName) {
        return create(email, rawPassword, fullName, Role.EMPLOYEE);
    }

    /** Admin-only account creation with an explicit role. */
    @Transactional
    public User createUser(String email, String rawPassword, String fullName, Role role) {
        return create(email, rawPassword, fullName, role);
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {
        return userRepository.existsByEmail(normalize(email));
    }

    @Transactional(readOnly = true)
    public User authenticate(String email, String rawPassword) {
        Optional<User> found = userRepository.findByEmail(normalize(email));
        String hash = found.map(User::getPasswordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(rawPassword, hash);
        if (found.isEmpty() || !passwordMatches) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return found.get();
    }

    @Transactional(readOnly = true)
    public List<User> listUsers() {
        return userRepository.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
    }

    /** An admin cannot change their own role, so the last admin cannot lock everyone out. */
    @Transactional
    public User changeRole(Long actorUserId, Long targetUserId, Role newRole) {
        if (actorUserId.equals(targetUserId)) {
            throw new ConflictException("You cannot change your own role");
        }
        User target = getUser(targetUserId);
        target.setRole(newRole);
        return userRepository.save(target);
    }

    /** Used by managers to find people to add to a project. At most 10 results. */
    @Transactional(readOnly = true)
    public List<User> search(String query) {
        String q = query == null ? "" : query.trim();
        if (q.length() < SEARCH_MIN_LENGTH) {
            throw new IllegalArgumentException("Search text must be at least " + SEARCH_MIN_LENGTH + " characters");
        }
        return userRepository.findTop10ByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCaseOrderByFullNameAsc(q, q);
    }

    // ------------------------------------------- UserModuleApi (public contract)

    @Override
    @Transactional(readOnly = true)
    public boolean userExists(Long userId) {
        return userRepository.existsById(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findUserSummary(Long userId) {
        return userRepository.findById(userId)
                .map(u -> new UserSummary(u.getId(), u.getEmail(), u.getFullName(), u.getRole()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDisplay> findDisplayNames(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        if (userIds.size() > MAX_NAME_LOOKUP) {
            throw new IllegalArgumentException("At most " + MAX_NAME_LOOKUP + " users can be looked up at once");
        }
        return userRepository.findByIdIn(userIds).stream()
                .map(u -> new UserDisplay(u.getId(), u.getFullName()))
                .toList();
    }

    // ------------------------------------------------------------------ helpers

    private User create(String email, String rawPassword, String fullName, Role role) {
        String normalizedEmail = normalize(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email already registered");
        }
        return userRepository.save(
                new User(normalizedEmail, passwordEncoder.encode(rawPassword), fullName.trim(), role));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
