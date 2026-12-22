package br.com.anderson17ads.brazilbank.domain.credential;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RefreshTokenTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final LocalDateTime LOGIN = LocalDateTime.of(2026, 12, 22, 10, 0);
    private static final Duration SESSION = Duration.ofDays(7);

    @Test
    void shouldStartASessionThatEndsAfterTheSessionDuration() {
        // when
        RefreshToken token = RefreshToken.startSession(CUSTOMER_ID, "hash-1", LOGIN, SESSION);

        // then
        assertThat(token.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(token.getTokenHash()).isEqualTo("hash-1");
        assertThat(token.getCreatedAt()).isEqualTo(LOGIN);
        assertThat(token.getExpiresAt()).isEqualTo(LOGIN.plus(SESSION));
        assertThat(token.isUsableAt(LOGIN.plus(SESSION).minusSeconds(1))).isTrue();
        assertThat(token.isUsableAt(LOGIN.plus(SESSION))).isFalse();
    }

    @Test
    void shouldStartANewSessionAtEachLogin() {
        // when
        RefreshToken first = RefreshToken.startSession(CUSTOMER_ID, "hash-1", LOGIN, SESSION);
        RefreshToken second = RefreshToken.startSession(CUSTOMER_ID, "hash-2", LOGIN, SESSION);

        // then
        assertThat(first.getFamilyId()).isNotEqualTo(second.getFamilyId());
    }

    @Test
    void shouldGiveTheNextTokenOfTheSameSessionWhenRotated() {
        // given
        RefreshToken current = RefreshToken.startSession(CUSTOMER_ID, "hash-1", LOGIN, SESSION);
        LocalDateTime later = LOGIN.plusDays(3);

        // when
        RefreshToken next = current.rotate("hash-2", later);

        // then the used one no longer works, and the session does not get longer
        assertThat(current.isUsed()).isTrue();
        assertThat(current.getUsedAt()).isEqualTo(later);
        assertThat(current.isUsableAt(later)).isFalse();
        assertThat(next.getId()).isNotEqualTo(current.getId());
        assertThat(next.getFamilyId()).isEqualTo(current.getFamilyId());
        assertThat(next.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(next.getTokenHash()).isEqualTo("hash-2");
        assertThat(next.getCreatedAt()).isEqualTo(later);
        assertThat(next.getExpiresAt()).isEqualTo(current.getExpiresAt());
        assertThat(next.isUsableAt(later)).isTrue();
    }

    @Test
    void shouldNotRotateATokenThatIsNoLongerUsable() {
        // given
        RefreshToken used = RefreshToken.startSession(CUSTOMER_ID, "hash-1", LOGIN, SESSION);
        used.rotate("hash-2", LOGIN.plusHours(1));
        RefreshToken expired = RefreshToken.startSession(CUSTOMER_ID, "hash-3", LOGIN, SESSION);
        RefreshToken revoked = new RefreshToken(UUID.randomUUID(), CUSTOMER_ID, UUID.randomUUID(), "hash-4", LOGIN,
                LOGIN.plus(SESSION), null, LOGIN.plusHours(1));

        // when / then
        assertThatThrownBy(() -> used.rotate("hash-5", LOGIN.plusHours(2))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> expired.rotate("hash-6", LOGIN.plus(SESSION))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> revoked.rotate("hash-7", LOGIN.plusHours(2))).isInstanceOf(IllegalStateException.class);
        assertThat(revoked.isRevoked()).isTrue();
    }
}
