package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.LogoutCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;
import br.com.anderson17ads.brazilbank.application.command.auth.ResetPasswordCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword.ChangePasswordUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.application.usecase.auth.login.LoginUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.logout.LogoutUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.refresh.RefreshAccessTokenUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset.RequestPasswordResetUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordResetCodeException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidRefreshTokenException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.WrongCurrentPasswordException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(LoggedInCustomer.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(AuthController.class)
class AuthControllerTest {

    private static final String BODY = "{\"email\": \"maria.silva@example.com\", \"password\": \"my-password-123\"}";
    private static final String REFRESH_BODY = "{\"refresh_token\": \"old-secret\"}";
    private static final AuthTokens TOKENS =
            new AuthTokens(new AccessToken("a.b.c", Duration.ofMinutes(15)), "refresh-secret");
    private static final String RESET_BODY = "{\"email\": \"maria.silva@example.com\", \"code\": \"04817263\", "
            + "\"new_password\": \"my-new-password-456\"}";
    private static final String CHANGE_BODY =
            "{\"current_password\": \"my-password-123\", \"new_password\": \"my-new-password-456\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoginUseCase loginUseCase;

    @MockitoBean
    private ChangePasswordUseCase changePasswordUseCase;

    @MockitoBean
    private RefreshAccessTokenUseCase refreshAccessTokenUseCase;

    @MockitoBean
    private LogoutUseCase logoutUseCase;

    @MockitoBean
    private RequestPasswordResetUseCase requestPasswordResetUseCase;

    @MockitoBean
    private ResetPasswordUseCase resetPasswordUseCase;

    @Test
    void shouldAcceptAPasswordResetRequestWithoutSayingWhetherTheEmailIsACustomer() throws Exception {
        // when / then
        mockMvc.perform(post("/auth/password-reset").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"maria.silva@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        ArgumentCaptor<RequestPasswordResetCommand> command = ArgumentCaptor.forClass(RequestPasswordResetCommand.class);
        verify(requestPasswordResetUseCase).execute(command.capture());
        assertThat(command.getValue().email()).isEqualTo("maria.silva@example.com");
    }

    @Test
    void shouldRefuseAPasswordResetRequestWithoutEmail() throws Exception {
        mockMvc.perform(post("/auth/password-reset").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verify(requestPasswordResetUseCase, never()).execute(any());
    }

    @Test
    void shouldSetTheNewPasswordWhenTheCodeIsConfirmed() throws Exception {
        // when / then
        mockMvc.perform(post("/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON).content(RESET_BODY))
                .andExpect(status().isNoContent());

        ArgumentCaptor<ResetPasswordCommand> command = ArgumentCaptor.forClass(ResetPasswordCommand.class);
        verify(resetPasswordUseCase).execute(command.capture());
        assertThat(command.getValue().email()).isEqualTo("maria.silva@example.com");
        assertThat(command.getValue().code()).isEqualTo("04817263");
        assertThat(command.getValue().newPassword()).isEqualTo("my-new-password-456");
    }

    @Test
    void shouldReturn422WhenTheResetCodeIsInvalid() throws Exception {
        // given
        doThrow(new InvalidPasswordResetCodeException()).when(resetPasswordUseCase).execute(any());

        // when / then
        mockMvc.perform(post("/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON).content(RESET_BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Invalid or expired code. Ask for a new one."));
    }

    @Test
    void shouldRefuseAResetWithoutTheCode() throws Exception {
        mockMvc.perform(post("/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"maria.silva@example.com\", \"new_password\": \"my-new-password-456\"}"))
                .andExpect(status().isBadRequest());
        verify(resetPasswordUseCase, never()).execute(any());
    }

    @Test
    void shouldReturnNewTokensWhenTheRefreshTokenIsValid() throws Exception {
        // given
        when(refreshAccessTokenUseCase.execute(any(RefreshAccessTokenCommand.class))).thenReturn(TOKENS);

        // when / then
        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.access_token").value("a.b.c"))
                .andExpect(jsonPath("$.refresh_token").value("refresh-secret"));

        ArgumentCaptor<RefreshAccessTokenCommand> command = ArgumentCaptor.forClass(RefreshAccessTokenCommand.class);
        verify(refreshAccessTokenUseCase).execute(command.capture());
        assertThat(command.getValue().refreshToken()).isEqualTo("old-secret");
    }

    @Test
    void shouldReturnUnauthorizedWhenTheRefreshTokenIsInvalid() throws Exception {
        // given
        when(refreshAccessTokenUseCase.execute(any(RefreshAccessTokenCommand.class)))
                .thenThrow(new InvalidRefreshTokenException());

        // when / then
        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired refresh token. Log in again."));
    }

    @Test
    void shouldReturnBadRequestWhenTheRefreshTokenIsMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verify(refreshAccessTokenUseCase, never()).execute(any());
    }

    @Test
    void shouldEndTheSessionWhenLoggingOut() throws Exception {
        // when / then
        mockMvc.perform(post("/auth/logout").contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
                .andExpect(status().isNoContent());

        ArgumentCaptor<LogoutCommand> command = ArgumentCaptor.forClass(LogoutCommand.class);
        verify(logoutUseCase).execute(command.capture());
        assertThat(command.getValue().refreshToken()).isEqualTo("old-secret");
    }

    @Test
    void shouldReturnTokenWhenLoginSucceeds() throws Exception {
        // given
        when(loginUseCase.execute(any(LoginCommand.class))).thenReturn(TOKENS);

        // when / then
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("User-Agent", "Mozilla/5.0 (iPhone)"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.access_token").value("a.b.c"))
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(900))
                .andExpect(jsonPath("$.refresh_token").value("refresh-secret"));

        ArgumentCaptor<LoginCommand> command = ArgumentCaptor.forClass(LoginCommand.class);
        verify(loginUseCase).execute(command.capture());
        assertThat(command.getValue().email()).isEqualTo("maria.silva@example.com");
        assertThat(command.getValue().password()).isEqualTo("my-password-123");
        assertThat(command.getValue().device()).isEqualTo("Mozilla/5.0 (iPhone)");
    }

    @Test
    void shouldLogInWithoutADeviceWhenTheClientSendsNoUserAgent() throws Exception {
        // given
        when(loginUseCase.execute(any(LoginCommand.class))).thenReturn(TOKENS);

        // when
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());

        // then
        ArgumentCaptor<LoginCommand> command = ArgumentCaptor.forClass(LoginCommand.class);
        verify(loginUseCase).execute(command.capture());
        assertThat(command.getValue().device()).isNull();
    }

    @Test
    void shouldReturnUnauthorizedWhenCredentialsAreWrong() throws Exception {
        // given
        when(loginUseCase.execute(any(LoginCommand.class))).thenThrow(new InvalidCredentialsException());

        // when / then
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @ParameterizedTest
    @CsvSource({"600000, 600", "1500, 2", "10, 1"})
    void shouldReturnTooManyRequestsWithSecondsToWaitRoundedUpWhenEmailIsLocked(long remainingMillis, String retryAfter)
            throws Exception {
        // given
        when(loginUseCase.execute(any(LoginCommand.class)))
                .thenThrow(new TooManyLoginAttemptsException(Duration.ofMillis(remainingMillis)));

        // when / then
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", retryAfter))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Too many failed login attempts. Try again later."));
    }

    @Test
    void shouldReturnBadRequestWhenFieldsAreMissing() throws Exception {
        // when / then
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));

        verify(loginUseCase, never()).execute(any());
    }

    @Test
    void shouldChangePasswordOfTheLoggedInCustomer() throws Exception {
        // when / then
        mockMvc.perform(put("/auth/password").contentType(MediaType.APPLICATION_JSON).content(CHANGE_BODY))
                .andExpect(status().isNoContent());

        ArgumentCaptor<ChangePasswordCommand> command = ArgumentCaptor.forClass(ChangePasswordCommand.class);
        verify(changePasswordUseCase).execute(command.capture());
        assertThat(command.getValue().customerId()).isEqualTo(LoggedInCustomer.ID);
        assertThat(command.getValue().currentPassword()).isEqualTo("my-password-123");
        assertThat(command.getValue().newPassword()).isEqualTo("my-new-password-456");
    }

    @Test
    void shouldReturnUnprocessableEntityWhenCurrentPasswordIsWrong() throws Exception {
        // given
        doThrow(new WrongCurrentPasswordException()).when(changePasswordUseCase).execute(any());

        // when / then: not 401, which would make the client think the session ended
        mockMvc.perform(put("/auth/password").contentType(MediaType.APPLICATION_JSON).content(CHANGE_BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Current password is wrong"));
    }

    @Test
    void shouldReturnBadRequestWhenPasswordsAreMissing() throws Exception {
        // when / then
        mockMvc.perform(put("/auth/password").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));

        verify(changePasswordUseCase, never()).execute(any());
    }
}
