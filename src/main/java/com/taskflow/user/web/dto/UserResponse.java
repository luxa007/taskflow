package com.taskflow.user.web.dto;

import com.taskflow.user.domain.Role;
import com.taskflow.user.domain.User;

import java.time.Instant;

/** Never includes the password hash. */
public record UserResponse(Long id, String email, String fullName, Role role, Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getCreatedAt());
    }
}
