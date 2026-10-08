package com.taskflow.workspace.project.repository;

import com.taskflow.workspace.project.domain.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Query("select p from Project p join p.memberIds m where m = :userId order by p.createdAt desc")
    List<Project> findByMember(@Param("userId") Long userId);
}
