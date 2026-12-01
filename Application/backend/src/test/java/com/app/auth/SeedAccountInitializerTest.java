package com.app.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class SeedAccountInitializerTest {
    // Low cost factor keeps the test fast; production uses the default.
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    // JUnit creates a new instance for every test, so each one starts from fresh demo accounts.
    private final AppUser admin = new AppUser("av.chen", encoder.encode("password123"), Roles.ADMIN);
    private final AppUser readonly = new AppUser("j.doe", encoder.encode("password123"), Roles.USER);
    private final AppUserRepository users = repositoryWith(admin, readonly);

    private static AppUserRepository repositoryWith(AppUser... accounts) {
        AppUserRepository repository = mock(AppUserRepository.class);
        for (AppUser account : accounts) {
            when(repository.findByUsername(account.getUsername())).thenReturn(Optional.of(account));
        }
        return repository;
    }

    private SeedAccountInitializer initializer(String adminPassword, String readonlyPassword, boolean readonlyEnabled) {
        return new SeedAccountInitializer(users, encoder, adminPassword, readonlyPassword, readonlyEnabled);
    }

    @Test
    void replacesDemoPasswordsWithConfiguredOnes() {
        initializer("Admin-Secret-2026", "Viewer-Secret-2026", true).run(null);

        assertThat(encoder.matches("Admin-Secret-2026", admin.getPasswordHash())).isTrue();
        assertThat(encoder.matches("password123", admin.getPasswordHash())).isFalse();
        assertThat(encoder.matches("Viewer-Secret-2026", readonly.getPasswordHash())).isTrue();
    }

    @Test
    void leavesPasswordsUnchangedWhenNothingConfigured() {
        initializer("", "", true).run(null);

        assertThat(encoder.matches("password123", admin.getPasswordHash())).isTrue();
        assertThat(readonly.isEnabled()).isTrue();
    }

    @Test
    void canDisableTheReadOnlyAccount() {
        initializer("Admin-Secret-2026", "", false).run(null);

        assertThat(readonly.isEnabled()).isFalse();
        assertThat(admin.isEnabled()).isTrue();
    }

    @Test
    void rejectsTooShortConfiguredPassword() {
        assertThatThrownBy(() -> initializer("short", "", true).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 10");
    }
}
