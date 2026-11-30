package io.github.pan4ife.eventticketing;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Stage auth-02, criterion 5: two registrations with the same email at the same moment end as one 201 and the
 * rest 409 — never 500 (the unique constraint on {@code users.email} is handled).
 *
 * <p>Runs a real server on a random port and sends real parallel HTTP requests, because MockMvc calls the app in
 * the test thread. A pass does not prove that the race actually happened (all requests may have been served one
 * after another), but a failure proves that a race is not handled.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class RegistrationConcurrencyTest {

    private static final int PARALLEL_REQUESTS = 10;
    /** Several rounds make it more likely that at least one round really hits the race. */
    private static final int ROUNDS = 5;

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyUsersTable() {
        jdbc.update("DELETE FROM users");
    }

    @Test
    void parallelRegistrationsWithSameEmailCreateExactlyOneUser() throws Exception {
        try (HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build()) {
            for (int round = 0; round < ROUNDS; round++) {
                String email = "race-" + round + "@example.com";

                List<Integer> statuses = registerInParallel(client, email);

                assertThat(Collections.frequency(statuses, 201))
                        .as("exactly one 201, round %d, statuses %s", round, statuses)
                        .isEqualTo(1);
                assertThat(Collections.frequency(statuses, 409))
                        .as("all others 409 (no 500), round %d, statuses %s", round, statuses)
                        .isEqualTo(PARALLEL_REQUESTS - 1);
                assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email))
                        .isEqualTo(1);
            }
        }
    }

    /** Sends {@link #PARALLEL_REQUESTS} registrations at once (all threads wait on one gate) and returns statuses. */
    private List<Integer> registerInParallel(HttpClient client, String email) throws Exception {
        String json = """
                {"email": "%s", "password": "Secret123!", "firstName": "Ann", "lastName": "Lee"}
                """.formatted(email);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/register"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        CountDownLatch ready = new CountDownLatch(PARALLEL_REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_REQUESTS)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < PARALLEL_REQUESTS; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return client.send(request, HttpResponse.BodyHandlers.discarding())
                            .statusCode();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        }
    }
}
