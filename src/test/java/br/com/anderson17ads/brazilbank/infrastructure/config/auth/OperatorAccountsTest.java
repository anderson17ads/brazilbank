package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperatorAccountsTest {

    // Made by Apache's htpasswd -niBC 10 (the "$2y$" variant), as the operators make their own lines
    private static final String OPERATOR_LINE = "operator:$2y$10$5/aF0HFP64rU85/JT3cpg.vN6dVzSFPEUlwV.UbGVZAw2zJNcOmXe";
    private static final String MARIA_LINE = "maria:$2y$10$k7mgPNzn7l8pfhyyN6KRZuIHl96scZYN2YIV1Y.pxtplgXMluGWYu";
    private static final PasswordEncoder ENCODER = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @TempDir
    private Path folder;

    @Test
    void shouldGiveEachOperatorTheirOwnPasswordWhenTheFileHasOneLinePerPerson() throws IOException {
        // when
        UserDetailsService operators = load("# operators", "", OPERATOR_LINE, "  " + MARIA_LINE + "  ");

        // then
        UserDetails operator = operators.loadUserByUsername("operator");
        UserDetails maria = operators.loadUserByUsername("maria");
        assertThat(ENCODER.matches("only-for-tests-operator", operator.getPassword())).isTrue();
        assertThat(ENCODER.matches("only-for-tests-maria-1", maria.getPassword())).isTrue();
        assertThat(ENCODER.matches("only-for-tests-operator", maria.getPassword())).isFalse();
        assertThat(maria.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_OPERATOR");
        assertThatThrownBy(() -> operators.loadUserByUsername("joao")).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void shouldAcceptTheHashesOfOtherBcryptTools() throws IOException {
        // given: Spring's own, "$2a$"
        String hash = ENCODER.encode("only-for-tests-joao-1").substring("{bcrypt}".length());

        // when
        UserDetails joao = load("joao:" + hash).loadUserByUsername("joao");

        // then
        assertThat(ENCODER.matches("only-for-tests-joao-1", joao.getPassword())).isTrue();
    }

    @Test
    void shouldRefuseToStartWhenTheFileIsMissing() {
        assertThatThrownBy(() -> OperatorAccounts.load(folder.resolve("missing.htpasswd"), "OPERATOR"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JOBS_OPERATORS_FILE")
                .hasMessageContaining("not found");
    }

    @Test
    void shouldRefuseToStartWhenThereIsNoOperator() {
        assertThatThrownBy(() -> load("# nobody yet", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("has no operator");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "maria:a-plain-password-in-the-file",
            "maria:{noop}a-plain-password-in-the-file",
            "maria",
            "maria:5f4dcc3b5aa765d61d8327deb882cf99"
    })
    void shouldRefuseAnythingButABcryptHash(String line) {
        assertThatThrownBy(() -> load(line))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("line 1: the password of maria is not a BCrypt hash")
                // the log of a failed start never shows what was in the file
                .hasMessageNotContaining("a-plain-password").hasMessageNotContaining("5f4dcc3b");
    }

    @Test
    void shouldRefuseAHashTooFastToGuessAgainst() {
        // htpasswd -B uses cost 5 when -C is not given
        assertThatThrownBy(() -> load("weak:$2y$05$V4ZFoXjemkwlbI9YUUTCguavrf1s7qKwl5fzDLTp1YV3gH53huNE."))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cost below 10");
    }

    @Test
    void shouldRefuseTheSameOperatorTwice() {
        assertThatThrownBy(() -> load(MARIA_LINE, OPERATOR_LINE, MARIA_LINE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("line 3: operator maria appears twice");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Maria", "maria silva", ":", "-maria"})
    void shouldRefuseANameThatIsNotSimple(String name) {
        assertThatThrownBy(() -> load(name + ":$2y$10$k7mgPNzn7l8pfhyyN6KRZuIHl96scZYN2YIV1Y.pxtplgXMluGWYu"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("the name must be");
    }

    private UserDetailsService load(String... lines) throws IOException {
        Path file = folder.resolve("operators.htpasswd");
        Files.write(file, java.util.List.of(lines));
        return OperatorAccounts.load(file, "OPERATOR");
    }
}
