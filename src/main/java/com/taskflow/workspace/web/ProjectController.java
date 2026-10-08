package com.taskflow.workspace.web;

import com.taskflow.shared.security.AuthenticatedUser;
import com.taskflow.workspace.project.domain.ProjectStatus;
import com.taskflow.workspace.service.WorkspaceService;
import com.taskflow.workspace.web.dto.ProjectResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final WorkspaceService workspaceService;

    public ProjectController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    /** The caller becomes the project's manager (and its first member). */
    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PostMapping
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal AuthenticatedUser user,
                                                  @Valid @RequestBody CreateProjectRequest req) {
        var project = workspaceService.createProject(
                user, req.name(), req.description(), req.startDate(), req.endDate());
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectResponse.from(project));
    }

    /** Projects the caller belongs to (all projects for an ADMIN). */
    @GetMapping
    public List<ProjectResponse> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return workspaceService.listProjectsFor(user).stream().map(ProjectResponse::from).toList();
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId) {
        return ProjectResponse.from(workspaceService.getProject(user, projectId));
    }

    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PutMapping("/{projectId}")
    public ProjectResponse update(@AuthenticationPrincipal AuthenticatedUser user,
                                  @PathVariable Long projectId,
                                  @Valid @RequestBody UpdateProjectRequest req) {
        return ProjectResponse.from(workspaceService.updateProject(
                user, projectId, req.name(), req.description(), req.startDate(), req.endDate(), req.status()));
    }

    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @PostMapping("/{projectId}/members/{userId}")
    public ProjectResponse addMember(@AuthenticationPrincipal AuthenticatedUser user,
                                     @PathVariable Long projectId, @PathVariable Long userId) {
        return ProjectResponse.from(workspaceService.addMember(user, projectId, userId));
    }

    @PreAuthorize("hasAnyRole('PROJECT_MANAGER','ADMIN')")
    @DeleteMapping("/{projectId}/members/{userId}")
    public ProjectResponse removeMember(@AuthenticationPrincipal AuthenticatedUser user,
                                        @PathVariable Long projectId, @PathVariable Long userId) {
        return ProjectResponse.from(workspaceService.removeMember(user, projectId, userId));
    }

    public record CreateProjectRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description,
            LocalDate startDate,
            LocalDate endDate) {}

    public record UpdateProjectRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description,
            LocalDate startDate,
            LocalDate endDate,
            @NotNull ProjectStatus status) {}
}
