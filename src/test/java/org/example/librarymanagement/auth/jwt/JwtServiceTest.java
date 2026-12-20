package org.example.librarymanagement.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.example.librarymanagement.auth.config.JwtProperties;
import org.example.librarymanagement.auth.security.AppUserDetails;
import org.example.librarymanagement.user.enums.Role;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789-abcdefghij-0123456789";
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private final JwtService service = new JwtService(new JwtProperties(SECRET, 60),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void generatedToken_canBeParsedBackToSameUser() {
        AppUserDetails user = new AppUserDetails(7L, "ali@example.com", "hash", Role.USER, 42L);

        AppUserDetails parsed = service.parse(service.generateToken(user)).orElseThrow();

        assertThat(parsed.getId()).isEqualTo(7L);
        assertThat(parsed.getEmail()).isEqualTo("ali@example.com");
        assertThat(parsed.getRole()).isEqualTo(Role.USER);
        assertThat(parsed.getMemberId()).isEqualTo(42L);
        assertThat(parsed.getPasswordHash()).isNull();
    }

    @Test
    void adminToken_hasNoMemberId() {
        AppUserDetails admin = new AppUserDetails(1L, "admin@example.com", "hash", Role.ADMIN, null);

        AppUserDetails parsed = service.parse(service.generateToken(admin)).orElseThrow();

        assertThat(parsed.getRole()).isEqualTo(Role.ADMIN);
        assertThat(parsed.getMemberId()).isNull();
    }

    @Test
    void tamperedToken_isRejected() {
        String token = service.generateToken(new AppUserDetails(7L, "a@b.az", "hash", Role.USER, 1L));

        String[] parts = token.split("\\.");
        char original = parts[1].charAt(10);
        char replacement = original == 'A' ? 'B' : 'A';
        parts[1] = parts[1].substring(0, 10) + replacement + parts[1].substring(11);
        String tamperedPayload = String.join(".", parts);

        assertThat(service.parse(tamperedPayload)).isEmpty();
        assertThat(service.parse("garbage")).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecret_isRejected() {
        JwtService other = new JwtService(new JwtProperties("another-secret-0123456789-abcdefghij-0123456789", 60),
                Clock.fixed(NOW, ZoneOffset.UTC));
        String token = other.generateToken(new AppUserDetails(7L, "a@b.az", "hash", Role.USER, 1L));

        assertThat(service.parse(token)).isEmpty();
    }

    @Test
    void expiredToken_isRejected() {
        String token = service.generateToken(new AppUserDetails(7L, "a@b.az", "hash", Role.USER, 1L));
        JwtService later = new JwtService(new JwtProperties(SECRET, 60),
                Clock.fixed(NOW.plusSeconds(61 * 60), ZoneOffset.UTC));

        assertThat(later.parse(token)).isEmpty();
    }
}
