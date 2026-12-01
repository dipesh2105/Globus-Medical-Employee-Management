package com.app.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies deployment-time settings to the two accounts seeded by Flyway, so a hosted
 * instance never runs with the published demo password:
 * <ul>
 *   <li>{@code APP_ADMIN_PASSWORD}: when set, becomes the password of {@code av.chen}.</li>
 *   <li>{@code APP_READONLY_PASSWORD}: when set, becomes the password of {@code j.doe}.</li>
 *   <li>{@code APP_READONLY_ENABLED=false}: disables the {@code j.doe} account.</li>
 * </ul>
 * Environment variables are the source of truth: they are re-applied on every start.
 */
@Component
public class SeedAccountInitializer implements ApplicationRunner {
    static final String ADMIN_USERNAME = "av.chen";
    static final String READONLY_USERNAME = "j.doe";
    static final String DEMO_PASSWORD = "password123";
    static final int MIN_PASSWORD_LENGTH = 10;
    private static final Logger LOGGER = LoggerFactory.getLogger(SeedAccountInitializer.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String adminPassword;
    private final String readonlyPassword;
    private final boolean readonlyEnabled;

    public SeedAccountInitializer(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.admin-password:}") String adminPassword,
            @Value("${app.seed.readonly-password:}") String readonlyPassword,
            @Value("${app.seed.readonly-enabled:true}") boolean readonlyEnabled) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.adminPassword = adminPassword;
        this.readonlyPassword = readonlyPassword;
        this.readonlyEnabled = readonlyEnabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        apply(ADMIN_USERNAME, adminPassword, true);
        apply(READONLY_USERNAME, readonlyPassword, readonlyEnabled);
    }

    private void apply(String username, String password, boolean enabled) {
        users.findByUsername(username).ifPresent(user -> {
            if (!password.isBlank()) {
                if (password.length() < MIN_PASSWORD_LENGTH) {
                    throw new IllegalStateException("Password configured for " + username
                            + " must be at least " + MIN_PASSWORD_LENGTH + " characters");
                }
                if (!passwordEncoder.matches(password, user.getPasswordHash())) {
                    user.setPasswordHash(passwordEncoder.encode(password));
                    LOGGER.info("Password for '{}' updated from configuration", username);
                }
            }
            if (user.isEnabled() != enabled) {
                user.setEnabled(enabled);
                LOGGER.info("Account '{}' {}", username, enabled ? "enabled" : "disabled");
            }
            if (enabled && passwordEncoder.matches(DEMO_PASSWORD, user.getPasswordHash())) {
                LOGGER.warn("Account '{}' still uses the published demo password. "
                        + "Set APP_ADMIN_PASSWORD / APP_READONLY_PASSWORD before exposing this instance.", username);
            }
            users.save(user);
        });
    }
}
