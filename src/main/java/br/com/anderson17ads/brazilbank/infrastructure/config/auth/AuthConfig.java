package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import br.com.anderson17ads.brazilbank.adapters.outbound.cache.CachingRefreshTokenRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaCredentialRepository;
import br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession.CheckSessionActiveUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession.CheckSessionActiveService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.cache.CacheManager;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaCredentialRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaLoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaLoginAttemptsRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaPasswordResetRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaPasswordResetEmailQueueAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.tracing.OutboxTracing;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmailQueue;
import br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets.DeliverPasswordResetEmailsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets.DeliverPasswordResetEmailsService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.passwordResetBacklog.GetPasswordResetEmailBacklogUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.passwordResetBacklog.GetPasswordResetEmailBacklogService;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaPasswordResetRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaRefreshTokenRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaRefreshTokenRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaTrustedDeviceRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential.JpaTrustedDeviceRepositoryAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.RandomPasswordResetCodesAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.RandomTokenSecretsAdapter;
import br.com.anderson17ads.brazilbank.adapters.outbound.security.SpringPasswordHasherAdapter;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.application.port.TokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.endSession.EndSessionService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.endSession.EndSessionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions.ListSessionsService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions.ListSessionsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts.PurgeInactiveLoginAttemptsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts.PurgeInactiveLoginAttemptsService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets.PurgeExpiredPasswordResetsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets.PurgeExpiredPasswordResetsService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens.PurgeExpiredRefreshTokensUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens.PurgeExpiredRefreshTokensService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeTrustedDevices.PurgeExpiredTrustedDevicesUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.purgeTrustedDevices.PurgeExpiredTrustedDevicesService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset.RequestPasswordResetUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset.RequestPasswordResetService;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordService;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;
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

    /**
     * The database repository wrapped by the cache of the ended sessions, asked in every request with an access token.
     */
    @Bean
    public RefreshTokenRepository refreshTokenRepository(
            JpaRefreshTokenRepository jpaRefreshTokenRepository,
            CacheManager cacheManager,
            CircuitBreaker cacheCircuitBreaker,
            @Value("${cache.session-revocations.time-to-live}") Duration timeToLive
    ) {
        return new CachingRefreshTokenRepository(
                new JpaRefreshTokenRepositoryAdapter(jpaRefreshTokenRepository),
                cacheManager.getCache(CachingRefreshTokenRepository.CACHE_NAME),
                cacheCircuitBreaker,
                timeToLive
        );
    }

    @Bean
    public CheckSessionActiveUseCase checkSessionActiveUseCase(RefreshTokenRepository refreshTokenRepository) {
        return new CheckSessionActiveService(refreshTokenRepository);
    }

    @Bean
    public TrustedDeviceRepository trustedDeviceRepository(JpaTrustedDeviceRepository jpaTrustedDeviceRepository) {
        return new JpaTrustedDeviceRepositoryAdapter(jpaTrustedDeviceRepository);
    }

    @Bean
    public PasswordResetRepository passwordResetRepository(
            JpaPasswordResetRepository jpaPasswordResetRepository, OutboxTracing outboxTracing
    ) {
        return new JpaPasswordResetRepositoryAdapter(jpaPasswordResetRepository, outboxTracing);
    }

    @Bean
    public PasswordResetEmailQueue passwordResetEmailQueue(JpaPasswordResetRepository jpaPasswordResetRepository) {
        return new JpaPasswordResetEmailQueueAdapter(jpaPasswordResetRepository);
    }

    /**
     * The same encoder as the passwords (BCrypt): the code is short, and only a slow hash protects it.
     */
    @Bean
    public PasswordResetCodes passwordResetCodes() {
        return new RandomPasswordResetCodesAdapter(PasswordEncoderFactories.createDelegatingPasswordEncoder());
    }

    /**
     * The secrets of the refresh tokens and of the device tokens.
     */
    @Bean
    public TokenSecrets tokenSecrets() {
        return new RandomTokenSecretsAdapter();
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
            TrustedDeviceRepository trustedDeviceRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenRepository refreshTokenRepository,
            TokenSecrets tokenSecrets,
            @Value("${auth.refresh-token.session-duration}") Duration sessionDuration,
            @Value("${auth.trusted-device.remember-for}") Duration rememberDeviceFor,
            UnitOfWork unitOfWork
    ) {
        return new LoginService(
                customerRepository, credentialRepository, loginAttemptsRepository, trustedDeviceRepository,
                passwordHasher, accessTokenIssuer, refreshTokenRepository, tokenSecrets, sessionDuration,
                rememberDeviceFor, unitOfWork
        );
    }

    @Bean
    public RefreshAccessTokenUseCase refreshAccessTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            TokenSecrets tokenSecrets,
            AccessTokenIssuer accessTokenIssuer,
            UnitOfWork unitOfWork
    ) {
        return new RefreshAccessTokenService(
                refreshTokenRepository, credentialRepository, tokenSecrets, accessTokenIssuer, unitOfWork
        );
    }

    @Bean
    public LogoutUseCase logoutUseCase(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            TokenSecrets tokenSecrets,
            UnitOfWork unitOfWork
    ) {
        return new LogoutService(refreshTokenRepository, credentialRepository, tokenSecrets, unitOfWork);
    }

    @Bean
    public ListSessionsUseCase listSessionsUseCase(RefreshTokenRepository refreshTokenRepository) {
        return new ListSessionsService(refreshTokenRepository);
    }

    @Bean
    public EndSessionUseCase endSessionUseCase(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            UnitOfWork unitOfWork
    ) {
        return new EndSessionService(refreshTokenRepository, credentialRepository, unitOfWork);
    }

    @Bean
    public ChangePasswordUseCase changePasswordUseCase(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            PasswordHasher passwordHasher,
            RefreshTokenRepository refreshTokenRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            UnitOfWork unitOfWork
    ) {
        return new ChangePasswordService(
                customerRepository, credentialRepository, loginAttemptsRepository, passwordHasher,
                refreshTokenRepository, trustedDeviceRepository, unitOfWork
        );
    }

    @Bean
    public RequestPasswordResetUseCase requestPasswordResetUseCase(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            UnitOfWork unitOfWork
    ) {
        return new RequestPasswordResetService(customerRepository, passwordResetRepository, unitOfWork);
    }

    @Bean
    public DeliverPasswordResetEmailsUseCase deliverPasswordResetEmailsUseCase(
            PasswordResetEmailQueue passwordResetEmailQueue,
            PasswordResetRepository passwordResetRepository,
            CustomerRepository customerRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordResetSender passwordResetSender,
            UnitOfWork unitOfWork
    ) {
        return new DeliverPasswordResetEmailsService(
                passwordResetEmailQueue, passwordResetRepository, customerRepository, passwordResetCodes,
                passwordResetSender, unitOfWork
        );
    }

    @Bean
    public GetPasswordResetEmailBacklogUseCase getPasswordResetEmailBacklogUseCase(
            PasswordResetEmailQueue passwordResetEmailQueue
    ) {
        return new GetPasswordResetEmailBacklogService(passwordResetEmailQueue);
    }

    @Bean
    public ResetPasswordUseCase resetPasswordUseCase(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            RefreshTokenRepository refreshTokenRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordHasher passwordHasher,
            UnitOfWork unitOfWork
    ) {
        return new ResetPasswordService(
                customerRepository, passwordResetRepository, credentialRepository, loginAttemptsRepository,
                refreshTokenRepository, trustedDeviceRepository, passwordResetCodes, passwordHasher, unitOfWork
        );
    }

    @Bean
    public PurgeExpiredPasswordResetsUseCase purgeExpiredPasswordResetsUseCase(
            PasswordResetRepository passwordResetRepository
    ) {
        return new PurgeExpiredPasswordResetsService(passwordResetRepository);
    }

    @Bean
    public PurgeInactiveLoginAttemptsUseCase purgeInactiveLoginAttemptsUseCase(
            LoginAttemptsRepository loginAttemptsRepository
    ) {
        return new PurgeInactiveLoginAttemptsService(loginAttemptsRepository);
    }

    @Bean
    public PurgeExpiredRefreshTokensUseCase purgeExpiredRefreshTokensUseCase(
            RefreshTokenRepository refreshTokenRepository
    ) {
        return new PurgeExpiredRefreshTokensService(refreshTokenRepository);
    }

    @Bean
    public PurgeExpiredTrustedDevicesUseCase purgeExpiredTrustedDevicesUseCase(
            TrustedDeviceRepository trustedDeviceRepository
    ) {
        return new PurgeExpiredTrustedDevicesService(trustedDeviceRepository);
    }
}
