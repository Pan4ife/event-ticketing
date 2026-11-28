package io.github.pan4ife.eventticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stage auth-01, criterion 2: the {@code users} table from Flyway migration V1 and its constraints.
 *
 * <p>Plain SQL through {@link JdbcTemplate}, so the test does not depend on the entity. Every test runs in a
 * transaction that is rolled back, and every row gets its own email, so tests do not see each other's rows.
 *
 * <p>Failures are checked by PostgreSQL error code (SQLSTATE), see
 * https://www.postgresql.org/docs/18/errcodes-appendix.html : 23502 not_null_violation, 23505 unique_violation,
 * 23514 check_violation.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class UsersTableTest {

    private static final String NOT_NULL_VIOLATION = "23502";
    private static final String CHECK_VIOLATION = "23514";

    private static final String INSERT_SQL = """
            INSERT INTO users (email, password_hash, first_name, last_name, role, status, preferred_language,
                               created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void fullRowIsInsertedAndGetsGeneratedBigintIdentityId() {
        String email = uniqueEmail();
        Timestamp now = Timestamp.from(Instant.parse("2026-11-23T10:00:00Z"));

        Long id = jdbc.queryForObject(
                """
                INSERT INTO users (email, password_hash, first_name, last_name, role, status, preferred_language,
                                   created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, email, "$2a$10$hash", "Ann", "Lee", "USER", "ACTIVE", "en", now, now);

        assertThat(id).isNotNull().isPositive();
        assertThat(jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, id))
                .isEqualTo(email);

        Map<String, Object> idColumn = jdbc.queryForMap("""
                SELECT data_type, is_identity
                FROM information_schema.columns
                WHERE table_schema = current_schema() AND table_name = 'users' AND column_name = 'id'
                """);
        assertThat(idColumn).containsEntry("data_type", "bigint").containsEntry("is_identity", "YES");
    }

    @Test
    void secondRowWithSameEmailFails() {
        String email = uniqueEmail();
        insertUser(email, "$2a$10$hash", "USER", "ACTIVE");

        assertThrows(DuplicateKeyException.class, () -> insertUser(email, "$2a$10$other", "ADMIN", "ACTIVE"));
    }

    @Test
    void rowWithNullPasswordHashFails() {
        DataIntegrityViolationException ex = assertThrows(
                DataIntegrityViolationException.class, () -> insertUser(uniqueEmail(), null, "USER", "ACTIVE"));

        assertThat(sqlState(ex)).isEqualTo(NOT_NULL_VIOLATION);
        assertThat(ex.getMostSpecificCause().getMessage()).contains("column \"password_hash\"");
    }

    @Test
    void rowWithNullRoleFails() {
        DataIntegrityViolationException ex = assertThrows(
                DataIntegrityViolationException.class, () -> insertUser(uniqueEmail(), "$2a$10$hash", null, "ACTIVE"));

        assertThat(sqlState(ex)).isEqualTo(NOT_NULL_VIOLATION);
        assertThat(ex.getMostSpecificCause().getMessage()).contains("column \"role\"");
    }

    @Test
    void rowWithRoleGuestFails() {
        DataIntegrityViolationException ex = assertThrows(
                DataIntegrityViolationException.class,
                () -> insertUser(uniqueEmail(), "$2a$10$hash", "GUEST", "ACTIVE"));

        assertThat(sqlState(ex)).isEqualTo(CHECK_VIOLATION);
    }

    @Test
    void rowWithStatusDeletedFails() {
        DataIntegrityViolationException ex = assertThrows(
                DataIntegrityViolationException.class,
                () -> insertUser(uniqueEmail(), "$2a$10$hash", "USER", "DELETED"));

        assertThat(sqlState(ex)).isEqualTo(CHECK_VIOLATION);
    }

    /** Inserts a row where every other column has a valid value, so only the given values can break it. */
    private void insertUser(String email, String passwordHash, String role, String status) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update(INSERT_SQL, email, passwordHash, "Ann", "Lee", role, status, "en", now, now);
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private static String sqlState(DataIntegrityViolationException ex) {
        assertThat(ex.getMostSpecificCause()).isInstanceOf(SQLException.class);
        return ((SQLException) ex.getMostSpecificCause()).getSQLState();
    }
}
