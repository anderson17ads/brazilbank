package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/**
 * A request holds a database connection only while it talks to the database. The pool is small (10 connections),
 * so a connection held during slow work that does not need it makes the other requests wait in line.
 * A class of its own because the spy on the hasher needs an application context of its own.
 */
class DatabaseConnectionIntegrationTest extends IntegrationTest {

    @MockitoSpyBean
    private PasswordHasher passwordHasher;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private RestTestClient withoutToken;

    @Test
    void shouldReleaseTheConnectionBeforeHashingThePasswordWhenSigningUp() throws SQLException {
        // given: the sign up reads the database (e-mail and CPF in use?) before hashing the password
        HikariPoolMXBean pool = dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean();
        AtomicInteger connectionsInUseWhileHashing = new AtomicInteger(-1);
        doAnswer(invocation -> {
            connectionsInUseWhileHashing.set(pool.getActiveConnections());
            return invocation.callRealMethod();
        }).when(passwordHasher).hash(any());

        // when
        HttpStatus status = HttpStatus.valueOf(withoutToken.post().uri("/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"name": "Maria Silva", "email": "maria@example.com", "document": "529.982.247-25",
                         "phone": "11987654321", "birth_date": "1990-05-15", "password": "my-password-123"}""")
                .exchange()
                .returnResult(String.class)
                .getStatus()
                .value());

        // then: the reads gave their connection back; hashing, slow on purpose, holds none
        assertThat(status).isEqualTo(HttpStatus.CREATED);
        assertThat(connectionsInUseWhileHashing).hasValue(0);
    }
}
