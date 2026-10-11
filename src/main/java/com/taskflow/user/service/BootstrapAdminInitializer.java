package com.taskflow.user.service;

import com.taskflow.user.domain.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first ADMIN account at startup when TASKFLOW_ADMIN_EMAIL and TASKFLOW_ADMIN_PASSWORD
 * are configured, and does nothing otherwise. Public registration can never create an admin, so
 * this is the only way the first one comes to exist. Nothing is configured by default outside the
 * dev profile.
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final UserService userService;
    private final String email;
    private final String password;
    private final String fullName;

    public BootstrapAdminInitializer(UserService userService,
                                     @Value("${taskflow.bootstrap-admin.email:}") String email,
                                     @Value("${taskflow.bootstrap-admin.password:}") String password,
                                     @Value("${taskflow.bootstrap-admin.full-name:TaskFlow Admin}") String fullName) {
        this.userService = userService;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.info("No bootstrap admin configured; skipping");
            return;
        }
        if (userService.emailExists(email)) {
            log.info("Bootstrap admin already exists; skipping");
            return;
        }
        userService.createUser(email, password, fullName, Role.ADMIN);
        log.info("Bootstrap admin account created for {}", email);
    }
}
