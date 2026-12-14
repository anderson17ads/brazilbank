package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaCredentialRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaCredentialRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.SpringPasswordHasherAdapter;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

@Configuration
public class AuthConfig {
    @Bean
    public CredentialRepository credentialRepository(JpaCredentialRepository jpaCredentialRepository) {
        return new JpaCredentialRepositoryAdapter(jpaCredentialRepository);
    }

    /**
     * BCrypt today. Each hash records its algorithm ("{bcrypt}..."), so changing it later keeps old passwords working.
     */
    @Bean
    public PasswordHasher passwordHasher() {
        return new SpringPasswordHasherAdapter(PasswordEncoderFactories.createDelegatingPasswordEncoder());
    }

    @Bean
    public LoginUseCase loginUseCase(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer
    ) {
        return new LoginUseCaseAdapter(customerRepository, credentialRepository, passwordHasher, accessTokenIssuer);
    }
}
