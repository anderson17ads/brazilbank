package br.com.anderson17ads.brazilbank.adapters.outbound.security;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RandomRefreshTokenSecretsAdapterTest {

    private final RandomRefreshTokenSecretsAdapter secrets = new RandomRefreshTokenSecretsAdapter();

    @Test
    void shouldGenerateA256BitSecretSafeForAUrl() {
        // when
        String secret = secrets.generate();

        // then: 32 bytes in Base64 without padding
        assertThat(secret).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void shouldNeverRepeatASecret() {
        Set<String> generated = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            generated.add(secrets.generate());
        }
        assertThat(generated).hasSize(1000);
    }

    @Test
    void shouldGiveTheSameHashForTheSameSecretAndNeverTheSecretItself() {
        // given
        String secret = secrets.generate();

        // when
        String hash = secrets.hash(secret);

        // then: found by the hash, which the database CHECK expects in this format
        assertThat(secrets.hash(secret)).isEqualTo(hash);
        assertThat(hash).matches("[0-9a-f]{64}").doesNotContain(secret);
        assertThat(secrets.hash(secrets.generate())).isNotEqualTo(hash);
    }
}
