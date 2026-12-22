package br.com.anderson17ads.brazilbank.adapters.outbound.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RandomPasswordResetCodesAdapterTest {

    private final RandomPasswordResetCodesAdapter codes =
            new RandomPasswordResetCodesAdapter(PasswordEncoderFactories.createDelegatingPasswordEncoder());

    @Test
    void shouldGenerateEightDigitsKeepingTheLeadingZeros() {
        Set<String> generated = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            generated.add(codes.generate());
        }

        assertThat(generated).allMatch(code -> code.matches("\\d{8}"));
        // 1000 draws out of 100 million: a repeat would mean the codes are not random
        assertThat(generated).hasSize(1000);
    }

    @Test
    void shouldKeepASlowHashThatMatchesOnlyTheCode() {
        // when
        String hash = codes.hash("04817263");

        // then
        assertThat(hash).startsWith("{bcrypt}").doesNotContain("04817263");
        assertThat(codes.matches("04817263", hash)).isTrue();
        assertThat(codes.matches("04817264", hash)).isFalse();
        assertThat(codes.matches(null, hash)).isFalse();
    }

    @Test
    void shouldSaltEachHash() {
        assertThat(codes.hash("04817263")).isNotEqualTo(codes.hash("04817263"));
    }
}
