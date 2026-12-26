package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import org.springframework.data.redis.serializer.RedisSerializer;

/**
 * Turns a value into JSON (the serializer it wraps) and encrypts it ({@link CacheCipher}); reading does the opposite.
 * The cache and the decorators see the value as before: only Redis sees it encrypted.
 */
public class EncryptedRedisSerializer<T> implements RedisSerializer<T> {
    private final RedisSerializer<T> json;
    private final CacheCipher cipher;

    public EncryptedRedisSerializer(RedisSerializer<T> json, CacheCipher cipher) {
        this.json = json;
        this.cipher = cipher;
    }

    @Override
    public byte[] serialize(T value) {
        return value == null ? null : cipher.encrypt(json.serialize(value));
    }

    @Override
    public T deserialize(byte[] bytes) {
        return bytes == null ? null : json.deserialize(cipher.decrypt(bytes));
    }
}
