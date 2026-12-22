package com.stockflow.users;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Creates the first administrator from configuration while the system has no users. */
@Component
class BootstrapAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final UserRepository users;
    private final UserService userService;
    private final Settings settings;

    BootstrapAdmin(UserRepository users, UserService userService, Settings settings) {
        this.users = users;
        this.userService = userService;
        this.settings = settings;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        if (settings.email().isBlank() || settings.password().isBlank()) {
            log.warn("There are no users. Set ADMIN_EMAIL and ADMIN_PASSWORD to create the first administrator.");
            return;
        }
        userService.create(new CreateUserRequest(
                settings.name(), settings.email(), settings.password(), Role.ADMIN));
        log.info("First administrator created");
    }

    @ConfigurationProperties("stockflow.bootstrap-admin")
    record Settings(String name, String email, String password) {
    }
}
