package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.CleanupJobLauncher;
import br.com.anderson17ads.brazilbank.application.command.auth.ResetPasswordCommand;
import br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword.ResetPasswordUseCase;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordResetCodeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The whole reset against real services: the code leaves by SMTP to a Mailpit and is read back from it.
 */
@ExtendWith(OutputCaptureExtension.class)
class PasswordResetIntegrationTest extends IntegrationTest {

    private static final String EMAIL = "maria.silva@example.com";
    private static final String NEW_PASSWORD = "my-new-password-456";
    private static final Pattern CODE = Pattern.compile("\\b(\\d{8})\\b");
    private static final HttpClient MAILPIT = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private RestTestClient http;

    @Autowired
    private ResetPasswordUseCase resetPasswordUseCase;

    @Autowired
    private CleanupJobLauncher cleanupJobLauncher;

    private UUID customerId;

    @BeforeEach
    void setUp() throws Exception {
        MAILPIT.send(HttpRequest.newBuilder(URI.create(MailpitContainer.apiUrl() + "/messages")).DELETE().build(),
                HttpResponse.BodyHandlers.discarding());
        customerId = givenCustomer();
    }

    @Test
    void shouldLetTheCustomerChooseANewPasswordWithTheCodeSentByEmail() throws Exception {
        // given a session opened with the old password
        String refreshToken = login(PASSWORD).getResponseBody().path("refresh_token").asString();

        // when
        assertThat(requestReset(EMAIL).getStatus()).isEqualTo(HttpStatus.ACCEPTED);
        String code = codeSentTo(EMAIL);
        EntityExchangeResult<String> reset = confirm(code, NEW_PASSWORD);

        // then
        assertThat(reset.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(login(NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(login(PASSWORD).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        // every session ended, as in a password change
        assertThat(http.post().uri("/auth/refresh").body(Map.of("refresh_token", refreshToken))
                .exchange().returnResult(String.class).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        // the code works once
        assertThat(confirm(code, "another-password-789").getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void shouldKeepOnlyASlowHashOfTheCodeAndNeverLogIt(CapturedOutput output) throws Exception {
        // when
        requestReset(EMAIL);
        String code = codeSentTo(EMAIL);

        // then
        String stored = jdbcTemplate.queryForObject("SELECT code_hash FROM password_resets", String.class);
        assertThat(stored).startsWith("{bcrypt}").doesNotContain(code);
        assertThat(output).contains("Password reset e-mail sent").doesNotContain(code);
    }

    @Test
    void shouldAnswerTheSameAndSendNothingWhenTheEmailIsNotACustomer() throws Exception {
        // when
        EntityExchangeResult<String> unknown = requestReset("nobody@example.com");
        requestReset(EMAIL);

        // then: the same answer, and only the customer's e-mail ever arrives
        assertThat(unknown.getStatus()).isEqualTo(HttpStatus.ACCEPTED);
        codeSentTo(EMAIL);
        assertThat(messages()).hasSize(1);
        assertThat(count("password_resets")).isEqualTo(1);
    }

    @Test
    void shouldNotSendAnotherCodeWithinAMinute() throws Exception {
        // given
        requestReset(EMAIL);
        String code = codeSentTo(EMAIL);

        // when
        EntityExchangeResult<String> again = requestReset(EMAIL);

        // then: the same answer, no second e-mail, and the first code still works
        assertThat(again.getStatus()).isEqualTo(HttpStatus.ACCEPTED);
        Thread.sleep(500);
        assertThat(messages()).hasSize(1);
        assertThat(confirm(code, NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void shouldReplaceTheCodeWhenANewOneIsAskedAfterAMinute() throws Exception {
        // given
        requestReset(EMAIL);
        String first = codeSentTo(EMAIL);
        jdbcTemplate.update("UPDATE password_resets SET created_at = created_at - interval '2 minutes'");

        // when
        requestReset(EMAIL);
        await().atMost(Duration.ofSeconds(10)).until(() -> messages().size() == 2);
        String second = latestCode();

        // then
        assertThat(confirm(first, NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(confirm(second, NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void shouldRefuseEvenTheRightCodeAfterFiveWrongOnes() throws Exception {
        // given
        requestReset(EMAIL);
        String code = codeSentTo(EMAIL);
        String wrong = code.equals("00000000") ? "11111111" : "00000000";

        // when
        for (int i = 0; i < 5; i++) {
            assertThat(confirm(wrong, NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        // then
        assertThat(confirm(code, NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(login(PASSWORD).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldCountEveryWrongCodeWhenTriedAtTheSameTime() throws Exception {
        // given
        requestReset(EMAIL);
        String code = codeSentTo(EMAIL);
        String wrong = code.equals("00000000") ? "11111111" : "00000000";

        // when: without the lock, simultaneous tries would read the same count and save it plus one
        List<Object> results = Simultaneously.run(5, i -> () -> reset(wrong));

        // then
        assertThat(results).allMatch(InvalidPasswordResetCodeException.class::isInstance);
        assertThat(jdbcTemplate.queryForObject("SELECT failed_attempts FROM password_resets", Integer.class))
                .isEqualTo(5);
    }

    @Test
    void shouldLetTheRightCodeThroughOnlyOnceWhenUsedAtTheSameTime() throws Exception {
        // given
        requestReset(EMAIL);
        String code = codeSentTo(EMAIL);

        // when
        List<Object> results = Simultaneously.run(2, i -> () -> reset(code));

        // then
        assertThat(results).filteredOn("done"::equals).hasSize(1);
        assertThat(results).filteredOn(InvalidPasswordResetCodeException.class::isInstance).hasSize(1);
    }

    @Test
    void shouldCreateThePasswordOfACustomerRegisteredBeforePasswordsExisted() throws Exception {
        // given
        jdbcTemplate.update("DELETE FROM credentials");
        assertThat(login(PASSWORD).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // when
        requestReset(EMAIL);
        EntityExchangeResult<String> reset = confirm(codeSentTo(EMAIL), NEW_PASSWORD);

        // then
        assertThat(reset.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(login(NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldUnlockTheEmailForLoginsAfterTheReset() throws Exception {
        // given someone guessed passwords until the e-mail was locked
        for (int i = 0; i < 5; i++) {
            login("wrong-password");
        }
        assertThat(login(NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        // when
        requestReset(EMAIL);
        confirm(codeSentTo(EMAIL), NEW_PASSWORD);

        // then
        assertThat(login(NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldLimitTheRequestsOfOneAddress() throws Exception {
        // when
        for (int i = 0; i < 20; i++) {
            assertThat(requestReset("nobody" + i + "@example.com").getStatus()).isEqualTo(HttpStatus.ACCEPTED);
        }
        EntityExchangeResult<String> refused = requestReset("nobody@example.com");

        // then: the codes count too, so the limit cannot be dodged by switching routes
        assertThat(refused.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(refused.getResponseHeaders().getFirst("Retry-After")).isNotBlank();
        assertThat(confirm("00000000", NEW_PASSWORD).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldDeleteTheExpiredResetsInTheCleanup() throws Exception {
        // given one expired request and one that still works
        requestReset(EMAIL);
        codeSentTo(EMAIL);
        jdbcTemplate.update("UPDATE password_resets SET created_at = ?, expires_at = ?",
                LocalDateTime.now().minusHours(1), LocalDateTime.now().minusMinutes(45));
        UUID other = createOtherCustomer();
        jdbcTemplate.update("INSERT INTO password_resets (customer_id, code_hash, created_at, expires_at)"
                + " VALUES (?, 'hash', ?, ?)", other, LocalDateTime.now(), LocalDateTime.now().plusMinutes(15));

        // when
        cleanupJobLauncher.launch(LocalDate.now());

        // then
        assertThat(jdbcTemplate.queryForList("SELECT customer_id FROM password_resets", UUID.class))
                .containsExactly(other);
    }

    private Object reset(String code) {
        resetPasswordUseCase.execute(new ResetPasswordCommand(EMAIL, code, NEW_PASSWORD));
        return "done";
    }

    private UUID createOtherCustomer() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO customers (id, name, email, document, phone, birth_date, created_at)"
                + " VALUES (?, 'João Pereira', 'joao.pereira@example.com', '11144477735', '11912345678', ?, ?)",
                id, LocalDate.of(1985, 1, 1), LocalDateTime.now());
        return id;
    }

    private EntityExchangeResult<String> requestReset(String email) {
        return http.post().uri("/auth/password-reset").body(Map.of("email", email))
                .exchange().returnResult(String.class);
    }

    private EntityExchangeResult<String> confirm(String code, String newPassword) {
        return http.post().uri("/auth/password-reset/confirm")
                .body(Map.of("email", EMAIL, "code", code, "new_password", newPassword))
                .exchange().returnResult(String.class);
    }

    private EntityExchangeResult<JsonNode> login(String password) {
        return http.post().uri("/auth/login").body(Map.of("email", EMAIL, "password", password))
                .exchange().returnResult(JsonNode.class);
    }

    /**
     * Waits for the e-mail, sent on another thread, and reads the code in it.
     */
    private String codeSentTo(String email) throws Exception {
        await().atMost(Duration.ofSeconds(10)).until(() -> !messages().isEmpty());
        JsonNode message = messages().getFirst();
        assertThat(message.at("/To/0/Address").asString()).isEqualTo(email);
        return codeIn(message);
    }

    private String latestCode() throws Exception {
        return codeIn(messages().getFirst());
    }

    private String codeIn(JsonNode message) throws Exception {
        String text = get("/message/" + message.path("ID").asString()).path("Text").asString();
        Matcher matcher = CODE.matcher(text);
        assertThat(matcher.find()).as("code in the e-mail").isTrue();
        return matcher.group(1);
    }

    /**
     * Newest first.
     */
    private List<JsonNode> messages() throws Exception {
        return get("/messages").path("messages").valueStream().toList();
    }

    private static JsonNode get(String path) throws Exception {
        HttpResponse<String> response = MAILPIT.send(
                HttpRequest.newBuilder(URI.create(MailpitContainer.apiUrl() + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        return JSON.readTree(response.body());
    }
}
