package br.com.anderson17ads.brazilbank.adapters.inbound.security;

import br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession.CheckSessionActiveUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ActiveSessionValidatorTest {

    private static final String SESSION_CLAIM = "sid";
    private static final UUID SESSION_ID = UUID.randomUUID();

    private final CheckSessionActiveUseCase checkSessionActiveUseCase = mock(CheckSessionActiveUseCase.class);
    private final ActiveSessionValidator validator = new ActiveSessionValidator(checkSessionActiveUseCase, SESSION_CLAIM);

    @Test
    void shouldAcceptTheTokenOfAnActiveSession() {
        // given
        when(checkSessionActiveUseCase.execute(SESSION_ID)).thenReturn(true);

        // when
        OAuth2TokenValidatorResult result = validator.validate(token(SESSION_ID.toString()));

        // then
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void shouldRefuseTheTokenOfAnEndedSession() {
        // given
        when(checkSessionActiveUseCase.execute(SESSION_ID)).thenReturn(false);

        // when
        OAuth2TokenValidatorResult result = validator.validate(token(SESSION_ID.toString()));

        // then
        assertThat(result.getErrors()).singleElement()
                .satisfies(error -> assertThat(error.getErrorCode()).isEqualTo(OAuth2ErrorCodes.INVALID_TOKEN));
    }

    @Test
    void shouldRefuseATokenWithoutASessionWithoutAskingAnyone() {
        // when
        OAuth2TokenValidatorResult result = validator.validate(token(null));

        // then: every token this application issues has a session
        assertThat(result.hasErrors()).isTrue();
        verifyNoInteractions(checkSessionActiveUseCase);
    }

    @Test
    void shouldRefuseATokenWhoseSessionIsNotAnId() {
        // when
        OAuth2TokenValidatorResult result = validator.validate(token("not-a-session"));

        // then
        assertThat(result.hasErrors()).isTrue();
        verifyNoInteractions(checkSessionActiveUseCase);
    }

    private static Jwt token(String sessionId) {
        Jwt.Builder token = Jwt.withTokenValue("a.b.c")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900));
        if (sessionId != null) {
            token.claim(SESSION_CLAIM, sessionId);
        }
        return token.build();
    }
}
