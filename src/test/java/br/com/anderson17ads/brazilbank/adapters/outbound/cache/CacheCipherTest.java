package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.SerializationException;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CacheCipherTest {

    private static final byte[] PLAIN = "{\"email\":\"maria.silva@example.com\",\"document\":\"52998224725\"}"
            .getBytes(StandardCharsets.UTF_8);

    private final CacheCipher cipher = new CacheCipher(randomKey());

    @Test
    void shouldGiveBackWhatWasEncrypted() {
        // when / then
        assertThat(cipher.decrypt(cipher.encrypt(PLAIN))).isEqualTo(PLAIN);
    }

    @Test
    void shouldNotLetTheValueBeReadInRedis() {
        // when
        String stored = new String(cipher.encrypt(PLAIN), StandardCharsets.ISO_8859_1);

        // then
        assertThat(stored).doesNotContain("maria").doesNotContain("52998224725").doesNotContain("email");
    }

    @Test
    void shouldEncryptTheSameValueDifferentlyEachTime() {
        // when / then: a new nonce each time, so equal values do not look equal in Redis
        assertThat(cipher.encrypt(PLAIN)).isNotEqualTo(cipher.encrypt(PLAIN));
    }

    @Test
    void shouldRefuseAValueChangedInRedis() {
        // given
        byte[] stored = cipher.encrypt(PLAIN);
        stored[stored.length - 1] ^= 1;

        // when / then: GCM authenticates, so a change is refused instead of read
        assertThatThrownBy(() -> cipher.decrypt(stored)).isInstanceOf(SerializationException.class);
    }

    @Test
    void shouldRefuseAValueEncryptedWithAnotherKey() {
        // given: e.g. written before the key was changed
        byte[] stored = new CacheCipher(randomKey()).encrypt(PLAIN);

        // when / then
        assertThatThrownBy(() -> cipher.decrypt(stored)).isInstanceOf(SerializationException.class);
    }

    @Test
    void shouldRefuseAValueThatIsNotEncrypted() {
        // given: written by an older version, or by someone without the key
        assertThatThrownBy(() -> cipher.decrypt(PLAIN)).isInstanceOf(SerializationException.class);
        assertThatThrownBy(() -> cipher.decrypt(new byte[0])).isInstanceOf(SerializationException.class);
    }

    private static SecretKey randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return new SecretKeySpec(key, "AES");
    }
}
