package io.github.pan4ife.eventticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.LIST;
import static org.assertj.core.api.InstanceOfAssertFactories.MAP;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Stage auth-02, criteria 2 and 3: {@code POST /api/auth/register} and the error format.
 *
 * <p>Black-box: only HTTP + JSON, and the stored row is read with plain SQL ({@link JdbcTemplate}), so the test
 * does not depend on Slava's class names. The {@code users} table is emptied before every test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RegistrationTest {

    private static final String REGISTER_URL = "/api/auth/register";
    private static final String PASSWORD = "Secret123!";

    /** BCrypt hash: {@code $2a$}/{@code $2b$}/{@code $2y$}, cost, 53 chars of salt+hash; optional {bcrypt} prefix. */
    private static final String BCRYPT_REGEX = "^(\\{bcrypt\\})?\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyUsersTable() {
        jdbc.update("DELETE FROM users");
    }

    // ---- 201: successful registration ----

    @Test
    void validRegistrationReturns201WithUserData() {
        MvcTestResult result = register("ann@example.com", PASSWORD, "Ann", "Lee");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        Long storedId = jdbc.queryForObject("SELECT id FROM users WHERE email = 'ann@example.com'", Long.class);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.user.id")
                .asNumber()
                .satisfies(id -> assertThat(id.longValue()).isEqualTo(storedId));
        assertThat(result).bodyJson().extractingPath("$.user.email").isEqualTo("ann@example.com");
        assertThat(result).bodyJson().extractingPath("$.user.firstName").isEqualTo("Ann");
        assertThat(result).bodyJson().extractingPath("$.user.lastName").isEqualTo("Lee");
        assertThat(result).bodyJson().extractingPath("$.user.role").isEqualTo("USER");
    }

    @Test
    void registrationResponseHasNoPasswordOrHash() {
        MvcTestResult result = register("ann@example.com", PASSWORD, "Ann", "Lee");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        String storedHash =
                jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'ann@example.com'", String.class);
        // Checked on the raw text, so no field name like "password" or "passwordHash" can hide anywhere.
        assertThat(result)
                .bodyText()
                .doesNotContainIgnoringCase("password")
                .doesNotContain(PASSWORD)
                .doesNotContain(storedHash);
    }

    @Test
    void emailIsTrimmedAndLowercasedInResponse() {
        MvcTestResult result = register("  Ann@Example.com ", PASSWORD, "Ann", "Lee");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.user.email").isEqualTo("ann@example.com");
    }

    // ---- 409: duplicate email ----

    @Test
    void sameEmailAgainReturns409InErrorFormat() {
        assertThat(register("ann@example.com", PASSWORD, "Ann", "Lee")).hasStatus(HttpStatus.CREATED);

        MvcTestResult second = register("ann@example.com", "Other456!", "Anna", "Kim");

        assertErrorFormat(second, HttpStatus.CONFLICT);
        assertNoValidationErrors(second);
        assertThat(countUsers()).isEqualTo(1);
    }

    @Test
    void sameEmailInOtherLetterCaseReturns409() {
        assertThat(register("Ann@Example.com", PASSWORD, "Ann", "Lee")).hasStatus(HttpStatus.CREATED);

        MvcTestResult second = register("ann@example.com", "Other456!", "Anna", "Kim");

        assertErrorFormat(second, HttpStatus.CONFLICT);
        assertThat(countUsers()).isEqualTo(1);
    }

    // ---- 400: invalid body ----

    @Test
    void invalidEmailReturns400WithEmailValidationError() {
        MvcTestResult result = register("not-an-email", PASSWORD, "Ann", "Lee");

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("email");
        assertThat(countUsers()).isZero();
    }

    @Test
    void sevenCharacterPasswordReturns400WithPasswordValidationError() {
        MvcTestResult result = register("ann@example.com", "Abc123!", "Ann", "Lee");

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("password");
        assertThat(countUsers()).isZero();
    }

    @Test
    void missingFirstAndLastNameReturns400WithErrorsForBoth() {
        MvcTestResult result = post("""
                {"email": "ann@example.com", "password": "%s"}
                """.formatted(PASSWORD));

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("firstName", "lastName");
        assertThat(countUsers()).isZero();
    }

    // ---- 400: limits from BCrypt and from the users table (V1) ----

    @Test
    void seventyTwoCharacterPasswordIsAccepted() {
        String password = "Secret123!" + "a".repeat(62);
        assertThat(password).hasSize(72);

        MvcTestResult result = register("ann@example.com", password, "Ann", "Lee");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(countUsers()).isEqualTo(1);
    }

    @Test
    void seventyThreeCharacterPasswordReturns400WithPasswordValidationError() {
        // BCrypt uses at most 72 bytes of a password; a longer one must be a validation error, not a 500.
        String password = "Secret123!" + "a".repeat(63);
        assertThat(password).hasSize(73);

        MvcTestResult result = register("ann@example.com", password, "Ann", "Lee");

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("password");
        assertThat(countUsers()).isZero();
    }

    @Test
    void firstNameLongerThanColumnReturns400WithFirstNameValidationError() {
        // users.first_name is varchar(100) (V1__create_users.sql:6).
        MvcTestResult result = register("ann@example.com", PASSWORD, "A".repeat(101), "Lee");

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("firstName");
        assertThat(countUsers()).isZero();
    }

    @Test
    void lastNameLongerThanColumnReturns400WithLastNameValidationError() {
        // users.last_name is varchar(100) (V1__create_users.sql:7).
        MvcTestResult result = register("ann@example.com", PASSWORD, "Ann", "L".repeat(101));

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("lastName");
        assertThat(countUsers()).isZero();
    }

    @Test
    void emailLongerThanColumnReturns400WithEmailValidationError() {
        // users.email is varchar(255) (V1__create_users.sql:4). This address passes Hibernate Validator's @Email:
        // local part 64 chars (its limit is 64), domain 195 chars in labels of 63 (limits 255 and 63).
        String email = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(63) + ".com";
        assertThat(email).hasSize(260);

        MvcTestResult result = register(email, PASSWORD, "Ann", "Lee");

        assertErrorFormat(result, HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors[*].field")
                .asArray()
                .contains("email");
        assertThat(countUsers()).isZero();
    }

    @Test
    void validationErrorsIsAListOfFieldAndMessage() {
        MvcTestResult result = register("not-an-email", PASSWORD, "Ann", "Lee");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.validationErrors")
                .asArray()
                .isNotEmpty()
                .allSatisfy(entry -> assertThat(entry).asInstanceOf(MAP).containsKeys("field", "message"));
    }

    // ---- 405 / 415: wrong method or content type, still in the error format ----

    @Test
    void getOnRegisterReturns405InErrorFormat() {
        MvcTestResult result = mvc.get().uri(REGISTER_URL).exchange();

        assertErrorFormat(result, HttpStatus.METHOD_NOT_ALLOWED);
        assertNoValidationErrors(result);
        // RFC 9110 15.5.6: a 405 response must list the allowed methods in the Allow header.
        assertThat(result).hasHeader("Allow", "POST");
    }

    @Test
    void postWithTextPlainReturns415InErrorFormat() {
        MvcTestResult result = mvc.post()
                .uri(REGISTER_URL)
                .contentType(MediaType.TEXT_PLAIN)
                .content("""
                        {"email": "ann@example.com", "password": "%s", "firstName": "Ann", "lastName": "Lee"}
                        """.formatted(PASSWORD))
                .exchange();

        assertErrorFormat(result, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertNoValidationErrors(result);
        assertThat(countUsers()).isZero();
    }

    // ---- stored row (criterion 3) ----

    @Test
    void storedEmailIsLowercased() {
        assertThat(register("Ann@Example.com", PASSWORD, "Ann", "Lee")).hasStatus(HttpStatus.CREATED);

        assertThat(jdbc.queryForList("SELECT email FROM users", String.class)).containsExactly("ann@example.com");
    }

    @Test
    void storedPasswordIsBcryptHashNotRawPassword() {
        assertThat(register("ann@example.com", PASSWORD, "Ann", "Lee")).hasStatus(HttpStatus.CREATED);

        String hash =
                jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'ann@example.com'", String.class);
        assertThat(hash).isNotEqualTo(PASSWORD).doesNotContain(PASSWORD).matches(BCRYPT_REGEX);
    }

    @Test
    void newUserIsStoredWithRoleUserStatusActiveAndTimestamps() {
        assertThat(register("ann@example.com", PASSWORD, "Ann", "Lee")).hasStatus(HttpStatus.CREATED);

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT role, status, created_at, updated_at FROM users WHERE email = 'ann@example.com'");
        assertThat(row).containsEntry("role", "USER").containsEntry("status", "ACTIVE");
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("updated_at")).isNotNull();
    }

    // ---- helpers ----

    private MvcTestResult register(String email, String password, String firstName, String lastName) {
        return post("""
                {"email": "%s", "password": "%s", "firstName": "%s", "lastName": "%s"}
                """.formatted(email, password, firstName, lastName));
    }

    private MvcTestResult post(String json) {
        return mvc.post()
                .uri(REGISTER_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    /** Error body from the stage contract: timestamp, status, error, message, path. */
    private static void assertErrorFormat(MvcTestResult result, HttpStatus status) {
        assertThat(result).hasStatus(status);
        assertThat(result).bodyJson().extractingPath("$.timestamp").isNotNull();
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(status.value());
        assertThat(result).bodyJson().extractingPath("$.error").asString().isNotBlank();
        assertThat(result).bodyJson().extractingPath("$.message").asString().isNotBlank();
        assertThat(result).bodyJson().extractingPath("$.path").isEqualTo(REGISTER_URL);
    }

    /** {@code validationErrors} is only for 400: here it may be absent, null or empty, but never filled. */
    private static void assertNoValidationErrors(MvcTestResult result) {
        String body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        // DEFAULT_PATH_LEAF_TO_NULL: a missing field reads as null, so "absent" and "null" pass the same way.
        Object validationErrors = JsonPath.using(
                        Configuration.defaultConfiguration().addOptions(Option.DEFAULT_PATH_LEAF_TO_NULL))
                .parse(body)
                .read("$.validationErrors");
        assertThat(validationErrors)
                .satisfiesAnyOf(
                        value -> assertThat(value).isNull(),
                        value -> assertThat(value).asInstanceOf(LIST).isEmpty());
    }

    private int countUsers() {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
        return count == null ? 0 : count;
    }
}
