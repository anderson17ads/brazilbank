package br.com.anderson17ads.brazilbank.adapters.outbound.cache;

import org.springframework.data.redis.serializer.SerializationException;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/**
 * Encrypts what goes to Redis with AES-GCM, so whoever reads Redis (with the password, or a copy of its memory or of
 * its traffic) sees only noise. GCM also authenticates: a value changed in Redis, or written without the key, is
 * refused instead of read.
 * <p>
 * Each value: one byte for the format, then the 12 random bytes of the nonce (never repeated with the same key, which
 * GCM requires), then the encrypted value with its 16-byte tag.
 * <p>
 * The key is never in Redis. Changing it only empties the cache: what was encrypted with the old one is unreadable,
 * and the cache reads it as a miss (see the decorators), so the database answers until each entry is written again.
 */
public class CacheCipher {
    private static final byte FORMAT = 1;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int HEADER_BYTES = 1 + NONCE_BYTES;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public CacheCipher(SecretKey key) {
        this.key = key;
    }

    public byte[] encrypt(byte[] plain) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] encrypted = cipher.doFinal(plain);
            return ByteBuffer.allocate(HEADER_BYTES + encrypted.length).put(FORMAT).put(nonce).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Every Java has AES-GCM", e);
        }
    }

    /**
     * @throws SerializationException when the value is not one this key encrypted (another key, changed, not
     *                                encrypted at all): an unreadable entry, not a failure of Redis
     */
    public byte[] decrypt(byte[] stored) {
        if (stored.length <= HEADER_BYTES || stored[0] != FORMAT) {
            throw new SerializationException("Cache entry is not encrypted with this format");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, stored, 1, NONCE_BYTES));
            return cipher.doFinal(stored, HEADER_BYTES, stored.length - HEADER_BYTES);
        } catch (GeneralSecurityException e) {
            // Only the type: the message says nothing useful, and the value is never logged
            throw new SerializationException("Cache entry cannot be decrypted with this key: "
                    + e.getClass().getSimpleName());
        }
    }
}
