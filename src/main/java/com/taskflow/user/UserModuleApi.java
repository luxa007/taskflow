package com.taskflow.user;

import com.taskflow.user.domain.Role;

import java.util.Optional;

/**
 * The ONLY contract other modules (workspace, notification) are allowed to
 * depend on. Nobody outside the user package may import User, UserRepository,
 * or any user.domain/.repository/.service class directly.
 *
 * This interface is exactly what a UserServiceClient (OpenFeign) would look
 * like if this module were extracted into a real Identity microservice —
 * which is the point.
 */
public interface UserModuleApi {

    boolean userExists(Long userId);

    Optional<UserSummary> findUserSummary(Long userId);

    record UserSummary(Long id, String email, String fullName, Role role) {}
}
