package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.util.Optional;
import java.util.UUID;

public class LoginUseCaseAdapter implements LoginUseCase {
    private final CustomerRepository customerRepository;
    private final CredentialRepository credentialRepository;
    private final PasswordHasher passwordHasher;
    private final AccessTokenIssuer accessTokenIssuer;
    private final String decoyHash;

    public LoginUseCaseAdapter(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer
    ) {
        this.customerRepository = customerRepository;
        this.credentialRepository = credentialRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenIssuer = accessTokenIssuer;
        this.decoyHash = passwordHasher.hash(Password.of(UUID.randomUUID().toString()));
    }

    /**
     * An unknown e-mail is also compared, against a hash that matches nothing. Without it the answer would
     * come much faster than for a wrong password, and the time alone would reveal who is a customer.
     */
    @Override
    public AccessToken execute(LoginCommand command) {
        Optional<Credential> credential = findCredential(Email.of(command.getEmail()));
        String hash = credential.map(Credential::getPasswordHash).orElse(decoyHash);

        boolean passwordMatches = passwordHasher.matches(command.getPassword(), hash);
        if (!credential.isPresent() || !passwordMatches) {
            throw new InvalidCredentialsException();
        }

        return accessTokenIssuer.issue(credential.get().getCustomerId());
    }

    private Optional<Credential> findCredential(Email email) {
        return customerRepository.findByEmail(email)
                .flatMap(customer -> credentialRepository.findByCustomerId(customer.getId()));
    }
}
