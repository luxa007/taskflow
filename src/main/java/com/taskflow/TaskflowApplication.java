package com.taskflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * TaskFlow — single deployable Spring Boot application.
 *
 * Internally organized as bounded modules (user, workspace, notification, shared)
 * with enforced boundaries (see architecture.ModuleBoundaryTest). Modules are
 * designed to be extracted into independently deployable microservices later
 * without requiring changes to their public *ModuleApi contracts.
 */
@SpringBootApplication
public class TaskflowApplication {
    public static void main(String[] args) {
        SpringApplication.run(TaskflowApplication.class, args);
    }
}
