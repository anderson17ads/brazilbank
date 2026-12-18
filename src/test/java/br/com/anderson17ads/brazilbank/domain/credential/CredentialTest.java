package br.com.anderson17ads.brazilbank.domain.credential;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CredentialTest {

    @Test
    void shouldNotHaveUpdateDateWhenCreated() {
        // when
        Credential credential = new Credential(UUID.randomUUID(), "hash");

        // then
        assertThat(credential.getCreatedAt()).isNotNull();
        assertThat(credential.getUpdatedAt()).isNull();
    }

    @Test
    void shouldReplaceHashAndMarkUpdateDateWhenPasswordChanges() {
        // given
        LocalDateTime createdAt = LocalDateTime.now().minusDays(30);
        Credential credential = new Credential(UUID.randomUUID(), "old-hash", createdAt, null);
        LocalDateTime before = LocalDateTime.now();

        // when
        credential.changePassword("new-hash");

        // then
        assertThat(credential.getPasswordHash()).isEqualTo("new-hash");
        assertThat(credential.getUpdatedAt()).isAfterOrEqualTo(before);
        assertThat(credential.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    void shouldRefuseMissingHashWhenPasswordChanges() {
        // given
        Credential credential = new Credential(UUID.randomUUID(), "old-hash");

        // when / then
        assertThatThrownBy(() -> credential.changePassword(null)).isInstanceOf(NullPointerException.class);
        assertThat(credential.getPasswordHash()).isEqualTo("old-hash");
    }
}
