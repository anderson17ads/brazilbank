package br.com.anderson17ads.brazilbank.infrastructure.config.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * The operators' accounts ({@link OperatorAccounts}), read again when the file changes: a new operator, or one whose
 * access was removed, takes effect at the next request, without restarting the API.
 * <p>
 * Each login only asks the system when the file was last changed (no reading): cheap, and logins of operators are few.
 * <p>
 * At start, a file that is not right stops the application, as before. Later, a file changed into something wrong
 * (a line cut in half, saved in the middle of an edit) keeps the accounts it had, and the log says why: a typo must
 * not lock every operator out, nor let anyone in.
 */
final class ReloadingOperatorAccounts implements UserDetailsService {
    private static final Logger log = LoggerFactory.getLogger(ReloadingOperatorAccounts.class);

    private final Path file;
    private final String role;
    private volatile Accounts current;

    ReloadingOperatorAccounts(Path file, String role) {
        this.file = file;
        this.role = role;
        this.current = new Accounts(versionOf(file), OperatorAccounts.load(file, role));
    }

    @Override
    public UserDetails loadUserByUsername(String name) {
        return upToDate().loadUserByUsername(name);
    }

    /**
     * Whether the name is of an operator: a failed login logs the name only then (a password typed in the name field
     * must not end up in the log).
     */
    boolean exists(String name) {
        try {
            upToDate().loadUserByUsername(name);
            return true;
        } catch (UsernameNotFoundException e) {
            return false;
        }
    }

    private UserDetailsService upToDate() {
        Accounts accounts = current;
        Version version = versionOf(file);
        if (version.equals(accounts.version())) {
            return accounts.operators();
        }
        synchronized (this) {
            if (!version.equals(current.version())) {
                current = reload(version);
            }
            return current.operators();
        }
    }

    /**
     * The version that could not be read is remembered too, so each login does not try (and log) it again.
     */
    private Accounts reload(Version version) {
        try {
            Accounts reloaded = new Accounts(version, OperatorAccounts.load(file, role));
            log.info("Operators file read again", kv("file", file.toString()));
            return reloaded;
        } catch (IllegalStateException invalid) {
            // The message never has a hash (see OperatorAccounts)
            log.error("Operators file changed into something invalid; keeping the accounts it had",
                    kv("problem", invalid.getMessage()));
            return new Accounts(version, current.operators());
        }
    }

    /**
     * When the file was changed, and its size: two saves in the same instant rarely have the same size. A missing
     * file is a version too, so its absence is noticed (and refused) once.
     */
    private static Version versionOf(Path file) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
            return new Version(attributes.lastModifiedTime().toInstant(), attributes.size());
        } catch (IOException missing) {
            return new Version(Instant.EPOCH, -1);
        }
    }

    private record Version(Instant modifiedAt, long size) {
    }

    private record Accounts(Version version, UserDetailsService operators) {
    }
}
