package br.com.anderson17ads.brazilbank.adapters.outbound.security;

import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import org.springframework.security.crypto.password.PasswordEncoder;

public class SpringPasswordHasherAdapter implements PasswordHasher {
    private final PasswordEncoder passwordEncoder;

    public SpringPasswordHasherAdapter(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String hash(Password password) {
        return passwordEncoder.encode(password.getValue());
    }

    @Override
    public boolean matches(String rawPassword, String hash) {
        return passwordEncoder.matches(rawPassword, hash);
    }
}
