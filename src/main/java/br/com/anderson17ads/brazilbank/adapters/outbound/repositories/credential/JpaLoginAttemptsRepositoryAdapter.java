package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaLoginAttemptsEntity;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class JpaLoginAttemptsRepositoryAdapter implements LoginAttemptsRepository {
    private final JpaLoginAttemptsRepository jpaLoginAttemptsRepository;

    public JpaLoginAttemptsRepositoryAdapter(JpaLoginAttemptsRepository jpaLoginAttemptsRepository) {
        this.jpaLoginAttemptsRepository = jpaLoginAttemptsRepository;
    }

    /**
     * Insert first, lock afterwards: "SELECT ... FOR UPDATE" locks only rows that exist, so without the insert
     * the first simultaneous logins of an e-mail would not wait for each other.
     */
    @Override
    public LoginAttempts lockByEmail(Email email) {
        String emailHash = hash(email);
        jpaLoginAttemptsRepository.insertIfAbsent(emailHash);
        return jpaLoginAttemptsRepository.findWithLockByEmailHash(emailHash)
                .map(entity -> toDomain(email, entity))
                .orElseThrow(() -> new IllegalStateException("Login attempts row was not created"));
    }

    @Override
    public void save(LoginAttempts attempts) {
        JpaLoginAttemptsEntity entity = new JpaLoginAttemptsEntity();
        entity.setEmailHash(hash(attempts.getEmail()));
        entity.setFailedCount(attempts.getFailedCount());
        entity.setFirstFailureAt(attempts.getFirstFailureAt());
        entity.setLockedUntil(attempts.getLockedUntil());
        jpaLoginAttemptsRepository.save(entity);
    }

    @Override
    public void deleteByEmail(Email email) {
        jpaLoginAttemptsRepository.deleteById(hash(email));
    }

    private static LoginAttempts toDomain(Email email, JpaLoginAttemptsEntity entity) {
        return new LoginAttempts(email, entity.getFailedCount(), entity.getFirstFailureAt(), entity.getLockedUntil());
    }

    /**
     * SHA-256 in hexadecimal. The e-mail is already normalized (lower case, no spaces) by the Email value object,
     * so "Maria@x.com" and "maria@x.com" share the same attempts.
     */
    static String hash(Email email) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(email.getValue().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JVM", e);
        }
    }
}
