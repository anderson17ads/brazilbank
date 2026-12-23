package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The operators' accounts, one per person, read from a file in the htpasswd format ("name:bcrypt-hash" per line), the
 * one Apache, nginx and many other tools use. Each person creates their own line with
 * {@code htpasswd -nBC 12 <name>}, so whoever installs the file never sees anyone's password.
 * <p>
 * Only BCrypt hashes are accepted, with a cost of at least {@link #MIN_COST}: a plain password, or a fast hash, in the
 * file would be the shared secret this replaces, with extra steps. Any line that is not right stops the application:
 * an operator silently missing would only be found out on the day of the problem.
 */
final class OperatorAccounts {
    static final int MIN_COST = 10;
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,63}");
    // $2y$ (htpasswd), $2a$ and $2b$ (other tools) are all BCrypt
    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$(\\d\\d)\\$[./A-Za-z0-9]{53}");
    private static final String COMMENT = "#";

    private OperatorAccounts() {
    }

    static UserDetailsService load(Path file, String role) {
        if (!Files.isRegularFile(file)) {
            throw invalid(file, "not found. Create it with one line per operator (see README)");
        }
        List<UserDetails> operators = new ArrayList<>();
        Set<String> names = new HashSet<>();
        List<String> lines = read(file);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith(COMMENT)) {
                continue;
            }
            UserDetails operator = parse(file, i + 1, line, role);
            if (!names.add(operator.getUsername())) {
                throw invalid(file, "line " + (i + 1) + ": operator " + operator.getUsername() + " appears twice");
            }
            operators.add(operator);
        }
        if (operators.isEmpty()) {
            throw invalid(file, "has no operator. Add one line per operator (see README)");
        }
        return new InMemoryUserDetailsManager(operators);
    }

    /**
     * The messages never show the hash: the log of a failed start is read by more people than the file.
     */
    private static UserDetails parse(Path file, int lineNumber, String line, String role) {
        int separator = line.indexOf(':');
        String name = separator < 0 ? line : line.substring(0, separator);
        if (!NAME.matcher(name).matches()) {
            throw invalid(file, "line " + lineNumber + ": the name must be lowercase letters, digits, '.', '_' or '-'");
        }
        Matcher hash = BCRYPT.matcher(separator < 0 ? "" : line.substring(separator + 1));
        if (!hash.matches()) {
            throw invalid(file, "line " + lineNumber + ": the password of " + name + " is not a BCrypt hash. "
                    + "Create the line with: htpasswd -nBC 12 " + name);
        }
        if (Integer.parseInt(hash.group(1)) < MIN_COST) {
            throw invalid(file, "line " + lineNumber + ": the hash of " + name + " has a cost below " + MIN_COST
                    + ", too fast to guess against. Create it again with: htpasswd -nBC 12 " + name);
        }
        return User.withUsername(name).password("{bcrypt}" + hash.group()).roles(role).build();
    }

    private static List<String> read(Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw invalid(file, "could not be read (" + e.getClass().getSimpleName() + ")");
        }
    }

    private static IllegalStateException invalid(Path file, String problem) {
        return new IllegalStateException("Operators file " + file + " (JOBS_OPERATORS_FILE) " + problem);
    }
}
