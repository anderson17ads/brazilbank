package br.com.anderson17ads.brazilbank.infrastructure.config.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CacheConfigTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void shouldRefuseToStartWhenTheRedisPasswordIsMissing(String password) {
        assertThatThrownBy(() -> CacheConfig.requirePassword(password))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Set REDIS_PASSWORD");
    }

    @Test
    void shouldAcceptARedisPassword() {
        assertThatCode(() -> CacheConfig.requirePassword("a-password")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "not base64!", "c2hvcnQ="})
    void shouldRefuseToStartWithoutAnEncryptionKeyOf32Bytes(String key) {
        assertThatThrownBy(() -> CacheConfig.encryptionKey(key))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Set CACHE_ENCRYPTION_KEY")
                .hasMessageContaining("openssl rand -base64 32");
    }

    @Test
    void shouldAcceptAnEncryptionKeyOf32Bytes() {
        assertThat(CacheConfig.encryptionKey("b25seS1mb3ItdGVzdHMtMDEyMzQ1Njc4OS0wMTIzNDU=").getEncoded()).hasSize(32);
    }

    @Test
    void shouldRefuseToStartWhenRedisIsReachedWithoutTls() {
        assertThatThrownBy(() -> CacheConfig.requireTls(false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("spring.data.redis.ssl.enabled=true")
                .hasMessageContaining("REDIS_CA_CERT");
    }

    @Test
    void shouldAcceptRedisThroughTls() {
        assertThatCode(() -> CacheConfig.requireTls(true)).doesNotThrowAnyException();
    }
}
