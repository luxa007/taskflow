package com.taskflow.workspace.project.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "projects", schema = "workspace_schema")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 2000)
    private String description;

    private LocalDate startDate;
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectStatus status = ProjectStatus.PLANNING;

    // Referenced by value: users live in the identity module.
    @Column(nullable = false)
    private Long managerId;

    // The manager is always a member. Small set, so loaded eagerly.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "project_members", schema = "workspace_schema",
            joinColumns = @JoinColumn(name = "project_id"))
    @Column(name = "user_id")
    private Set<Long> memberIds = new HashSet<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Project(String name, String description, Long managerId, LocalDate startDate, LocalDate endDate) {
        requireValidDates(startDate, endDate);
        this.name = name;
        this.description = description;
        this.managerId = managerId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.memberIds.add(managerId);
    }

    public void update(String name, String description, LocalDate startDate, LocalDate endDate,
                       ProjectStatus status) {
        requireValidDates(startDate, endDate);
        this.name = name;
        this.description = description;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = status;
    }

    public boolean isManagedBy(Long userId) {
        return managerId.equals(userId);
    }

    public boolean hasMember(Long userId) {
        return memberIds.contains(userId);
    }

    public void addMember(Long userId) {
        memberIds.add(userId);
    }

    public void removeMember(Long userId) {
        memberIds.remove(userId);
    }

    private static void requireValidDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("End date must not be before start date");
        }
    }
}
