package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaCredentialRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaCredentialRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaLoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaLoginAttemptsRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaPasswordResetRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaPasswordResetRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaRefreshTokenRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaRefreshTokenRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.RandomPasswordResetCodesAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.RandomRefreshTokenSecretsAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.SpringPasswordHasherAdapter;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.application.port.RefreshTokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts.PurgeInactiveLoginAttemptsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts.PurgeInactiveLoginAttemptsUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets.PurgeExpiredPasswordResetsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets.PurgeExpiredPasswordResetsUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens.PurgeExpiredRefreshTokensUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens.PurgeExpiredRefreshTokensUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset.RequestPasswordResetUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset.RequestPasswordResetUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import java.time.Duration;

@Configuration
public class AuthConfig {
    @Bean
    public CredentialRepository credentialRepository(JpaCredentialRepository jpaCredentialRepository) {
        return new JpaCredentialRepositoryAdapter(jpaCredentialRepository);
    }

    @Bean
    public LoginAttemptsRepository loginAttemptsRepository(JpaLoginAttemptsRepository jpaLoginAttemptsRepository) {
        return new JpaLoginAttemptsRepositoryAdapter(jpaLoginAttemptsRepository);
    }

    @Bean
    public RefreshTokenRepository refreshTokenRepository(JpaRefreshTokenRepository jpaRefreshTokenRepository) {
        return new JpaRefreshTokenRepositoryAdapter(jpaRefreshTokenRepository);
    }

    @Bean
    public PasswordResetRepository passwordResetRepository(JpaPasswordResetRepository jpaPasswordResetRepository) {
        return new JpaPasswordResetRepositoryAdapter(jpaPasswordResetRepository);
    }

    /**
     * The same encoder as the passwords (BCrypt): the code is short, and only a slow hash protects it.
     */
    @Bean
    public PasswordResetCodes passwordResetCodes() {
        return new RandomPasswordResetCodesAdapter(PasswordEncoderFactories.createDelegatingPasswordEncoder());
    }

    @Bean
    public RefreshTokenSecrets refreshTokenSecrets() {
        return new RandomRefreshTokenSecretsAdapter();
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
            LoginAttemptsRepository loginAttemptsRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenSecrets refreshTokenSecrets,
            @Value("${auth.refresh-token.session-duration}") Duration sessionDuration,
            UnitOfWork unitOfWork
    ) {
        return new LoginUseCaseAdapter(
                customerRepository, credentialRepository, loginAttemptsRepository, passwordHasher, accessTokenIssuer,
                refreshTokenRepository, refreshTokenSecrets, sessionDuration, unitOfWork
        );
    }

    @Bean
    public RefreshAccessTokenUseCase refreshAccessTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            RefreshTokenSecrets refreshTokenSecrets,
            AccessTokenIssuer accessTokenIssuer,
            UnitOfWork unitOfWork
    ) {
        return new RefreshAccessTokenUseCaseAdapter(
                refreshTokenRepository, credentialRepository, refreshTokenSecrets, accessTokenIssuer, unitOfWork
        );
    }

    @Bean
    public LogoutUseCase logoutUseCase(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            RefreshTokenSecrets refreshTokenSecrets,
            UnitOfWork unitOfWork
    ) {
        return new LogoutUseCaseAdapter(refreshTokenRepository, credentialRepository, refreshTokenSecrets, unitOfWork);
    }

    @Bean
    public ChangePasswordUseCase changePasswordUseCase(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            PasswordHasher passwordHasher,
            RefreshTokenRepository refreshTokenRepository,
            UnitOfWork unitOfWork
    ) {
        return new ChangePasswordUseCaseAdapter(
                customerRepository, credentialRepository, loginAttemptsRepository, passwordHasher,
                refreshTokenRepository, unitOfWork
        );
    }

    @Bean
    public RequestPasswordResetUseCase requestPasswordResetUseCase(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordResetSender passwordResetSender,
            UnitOfWork unitOfWork
    ) {
        return new RequestPasswordResetUseCaseAdapter(
                customerRepository, passwordResetRepository, passwordResetCodes, passwordResetSender, unitOfWork
        );
    }

    @Bean
    public ResetPasswordUseCase resetPasswordUseCase(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordHasher passwordHasher,
            UnitOfWork unitOfWork
    ) {
        return new ResetPasswordUseCaseAdapter(
                customerRepository, passwordResetRepository, credentialRepository, loginAttemptsRepository,
                refreshTokenRepository, passwordResetCodes, passwordHasher, unitOfWork
        );
    }

    @Bean
    public PurgeExpiredPasswordResetsUseCase purgeExpiredPasswordResetsUseCase(
            PasswordResetRepository passwordResetRepository
    ) {
        return new PurgeExpiredPasswordResetsUseCaseAdapter(passwordResetRepository);
    }

    @Bean
    public PurgeInactiveLoginAttemptsUseCase purgeInactiveLoginAttemptsUseCase(
            LoginAttemptsRepository loginAttemptsRepository
    ) {
        return new PurgeInactiveLoginAttemptsUseCaseAdapter(loginAttemptsRepository);
    }

    @Bean
    public PurgeExpiredRefreshTokensUseCase purgeExpiredRefreshTokensUseCase(
            RefreshTokenRepository refreshTokenRepository
    ) {
        return new PurgeExpiredRefreshTokensUseCaseAdapter(refreshTokenRepository);
    }
}
