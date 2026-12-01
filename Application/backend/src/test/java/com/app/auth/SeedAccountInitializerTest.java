package com.app.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SeedAccountInitializerTest {
    // Low cost factor keeps the test fast; production uses the default.
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Mock
    private AppUserRepository users;

    private AppUser admin;
    private AppUser readonly;

    @BeforeEach
    void seedDemoAccounts() {
        admin = new AppUser("av.chen", encoder.encode("password123"), Roles.ADMIN);
        readonly = new AppUser("j.doe", encoder.encode("password123"), Roles.USER);
        when(users.findByUsername("av.chen")).thenReturn(Optional.of(admin));
        when(users.findByUsername("j.doe")).thenReturn(Optional.of(readonly));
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
