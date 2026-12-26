package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReloadingOperatorAccountsTest {

    // Made by Apache's htpasswd -niBC 10, as in OperatorAccountsTest
    private static final String OPERATOR_LINE = "operator:$2y$10$5/aF0HFP64rU85/JT3cpg.vN6dVzSFPEUlwV.UbGVZAw2zJNcOmXe";
    private static final String MARIA_LINE = "maria:$2y$10$k7mgPNzn7l8pfhyyN6KRZuIHl96scZYN2YIV1Y.pxtplgXMluGWYu";

    @TempDir
    private Path folder;

    @Test
    void shouldLetANewOperatorInWithoutARestart() throws IOException {
        // given
        Path file = write(OPERATOR_LINE);
        ReloadingOperatorAccounts operators = new ReloadingOperatorAccounts(file, "OPERATOR");
        assertThat(operators.exists("maria")).isFalse();

        // when maria's line is added
        change(file, OPERATOR_LINE, MARIA_LINE);

        // then
        assertThat(operators.loadUserByUsername("maria").getUsername()).isEqualTo("maria");
    }

    @Test
    void shouldLockOutARemovedOperatorWithoutARestart() throws IOException {
        // given
        Path file = write(OPERATOR_LINE, MARIA_LINE);
        ReloadingOperatorAccounts operators = new ReloadingOperatorAccounts(file, "OPERATOR");
        assertThat(operators.exists("maria")).isTrue();

        // when
        change(file, OPERATOR_LINE);

        // then
        assertThatThrownBy(() -> operators.loadUserByUsername("maria")).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void shouldKeepTheAccountsItHadWhenTheFileChangesIntoSomethingInvalid() throws IOException {
        // given
        Path file = write(OPERATOR_LINE, MARIA_LINE);
        ReloadingOperatorAccounts operators = new ReloadingOperatorAccounts(file, "OPERATOR");

        // when a line is saved half written
        change(file, OPERATOR_LINE, "maria:$2y$10$k7mg");

        // then: a typo locks nobody out, and lets nobody new in
        assertThat(operators.exists("operator")).isTrue();
        assertThat(operators.exists("maria")).isTrue();
    }

    @Test
    void shouldKeepTheAccountsItHadWhenTheFileDisappears() throws IOException {
        // given
        Path file = write(OPERATOR_LINE);
        ReloadingOperatorAccounts operators = new ReloadingOperatorAccounts(file, "OPERATOR");

        // when
        Files.delete(file);

        // then
        assertThat(operators.exists("operator")).isTrue();
    }

    @Test
    void shouldStillRefuseToStartWithAnInvalidFile() throws IOException {
        // given
        Path file = write("operator:not-a-hash");

        // when / then: at start, a file that is not right stops the application, as before
        assertThatThrownBy(() -> new ReloadingOperatorAccounts(file, "OPERATOR"))
                .isInstanceOf(IllegalStateException.class);
    }

    private Path write(String... lines) throws IOException {
        return Files.writeString(folder.resolve("operators.htpasswd"), String.join("\n", lines));
    }

    /**
     * Some file systems keep the time of a change in whole seconds: a change made in the same second would look like
     * no change at all, so the test moves the time on.
     */
    private void change(Path file, String... lines) throws IOException {
        FileTime before = Files.getLastModifiedTime(file);
        write(lines);
        Files.setLastModifiedTime(file, FileTime.from(before.toInstant().plusSeconds(1)));
    }
}
