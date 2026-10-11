package com.taskflow.user.web;

import com.taskflow.shared.security.AuthenticatedUser;
import com.taskflow.user.UserModuleApi.UserDisplay;
import com.taskflow.user.domain.Role;
import com.taskflow.user.service.UserService;
import com.taskflow.user.web.dto.UserResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** The caller's own profile. */
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser caller) {
        return UserResponse.from(userService.getUser(caller.userId()));
    }

    /** Managers and admins look people up to add them to projects. At most 10 results. */
    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @GetMapping("/search")
    public List<UserResponse> search(@RequestParam String q) {
        return userService.search(q).stream().map(UserResponse::from).toList();
    }

    /** Display names for a list of user IDs, for any signed-in user (names only, no emails). */
    @GetMapping("/names")
    public List<UserDisplay> names(@RequestParam List<Long> ids) {
        return userService.findDisplayNames(ids);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public List<UserResponse> list() {
        return userService.listUsers().stream().map(UserResponse::from).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{userId}")
    public UserResponse get(@PathVariable Long userId) {
        return UserResponse.from(userService.getUser(userId));
    }

    /** Admin creates an account with any role (this is how managers are created). */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {
        var user = userService.createUser(req.email(), req.password(), req.fullName(), req.role());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    /** Admin changes someone else's role. Existing tokens keep the old role until they expire. */
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{userId}/role")
    public UserResponse changeRole(@AuthenticationPrincipal AuthenticatedUser caller,
                                   @PathVariable Long userId,
                                   @Valid @RequestBody ChangeRoleRequest req) {
        return UserResponse.from(userService.changeRole(caller.userId(), userId, req.role()));
    }

    public record CreateUserRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(max = 100) String fullName,
            @NotNull Role role) {}

    public record ChangeRoleRequest(@NotNull Role role) {}
}
