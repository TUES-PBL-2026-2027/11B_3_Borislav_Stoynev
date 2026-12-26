package com.brackethub.auth.service;

import com.brackethub.auth.entity.Role;
import com.brackethub.auth.repository.UserRepository;
import com.brackethub.config.admin.AdminProperties;
import com.brackethub.util.Texts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final AccountService accountService;
    private final AdminProperties adminProperties;

    public AdminBootstrap(UserRepository userRepository,
                          AccountService accountService,
                          AdminProperties adminProperties) {
        this.userRepository = userRepository;
        this.accountService = accountService;
        this.adminProperties = adminProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!adminProperties.isComplete()) {
            log.warn("No administrator exists and ADMIN_USERNAME, ADMIN_EMAIL or ADMIN_PASSWORD is not set");
            return;
        }
        accountService.createAccount(
                Texts.strip(adminProperties.username()),
                Texts.strip(adminProperties.email()),
                adminProperties.password(),
                Role.ADMIN
        );
        log.info("Initial administrator account created");
    }
}
