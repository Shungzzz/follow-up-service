package org.microservices.followup;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;

import javax.sql.DataSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@Tag("mysql")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
@SpringBootTest(
        classes = FollowUpServiceApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url="
                            +"jdbc:tc:mysql:8.0.36:///followup_test",

                "spring.datasource.driver-class-name="
                        + "org.testcontainers.jdbc.ContainerDatabaseDriver",

                "spring.datasource.username=test",
                "spring.datasource.password=test",
                "spring.sql.init.mode=never"
        }
)
public class FollowUpApiIntegrationTest {

    @LocalServerPort
    private int port;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final HttpClient client =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

    private static final String BODY = """
            {
                "customerId": 3,
                "reason": "Automated idempotency verification",
                "severity": "MEDIUM",
                "recommendedAction": "CONTACT_CUSTOMER"
            }
            """;

    @BeforeAll
    void initializeSchema(){

        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(
                        new ClassPathResource(
                                "followup-test-schema.sql"
                        ),
                        new ClassPathResource(
                                "migrations/V002__add_idempotency_key.sql"
                        )
                );

        populator.execute(dataSource);
    }

    private HttpResponse<String> send(
            String method,
            String path,
            String key,
            String body) throws Exception{

        HttpRequest.Builder builder =
                HttpRequest.newBuilder()
                        .uri(URI.create(
                                "http://127.0.0.1:"
                                + port + path
                        ))
                        .timeout(Duration.ofSeconds(20))
                        .header("Accept", "application/json");

        if (key != null){
            builder.header("Idempotency-Key", key);
        }

        if (body != null){
            builder.header("Content-Type", "application/json");
        }

        HttpRequest request = builder.method(
                method,
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body)
        ).build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private HttpResponse<String> post(
            String key,
            String body) throws Exception{

        return send("POST", "/follow-ups", key, body);
    }

    private int taskId(HttpResponse<String> response){

        return JsonPath.read(
                response.body(), "$.taskId"
        );
    }

    private long countByKey(String key){

        return jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM follow_up_tasks
                        WHERE idempotency_key = ?
                        """,
                Long.class,
                key
        );
    }

    @Test
    void shouldCreateAndReplaySameTask() throws Exception{

        String key= UUID.randomUUID().toString();

        HttpResponse<String> first = post(key, BODY);
        HttpResponse<String> replay = post(key, BODY);

        assertEquals(201, first.statusCode());
        assertEquals(200, replay.statusCode());

        assertEquals(
                taskId(first),
                taskId(replay)
        );

        assertEquals(1L, countByKey(key));

        assertEquals(
                "/follow-ups/" + taskId(first),
                first.headers()
                        .firstValue("Location")
                        .orElseThrow()
        );

        assertEquals(
                first.headers().firstValue("Location"),
                replay.headers().firstValue("Location")
        );
    }

    @Test
    void shouldRejectSameKeyWithChangePayload() throws Exception{

        String key = UUID.randomUUID().toString();

        HttpResponse<String> first = post(key, BODY);

        assertEquals(201, first.statusCode());

        String  changedBody = BODY.replace(
                "Automated idempotency verification",
                "Different follow-up reason"
        );

        HttpResponse<String> conflict = post(key, changedBody);

        assertEquals(409, conflict.statusCode());
        assertEquals(1L, countByKey(key));
    }

    @Test
    void shouldCreateSeparateTasksForDifferentKeys() throws Exception{

        String key1 = UUID.randomUUID().toString();
        String key2 = UUID.randomUUID().toString();

        HttpResponse<String> first = post(key1, BODY);
        HttpResponse<String> second = post(key2, BODY);

        assertEquals(201, first.statusCode());
        assertEquals(201, second.statusCode());

        assertNotEquals(
                taskId(first),
                taskId(second)
        );

        assertEquals(1L, countByKey(key1));
        assertEquals(1L, countByKey(key2));

    }

    @Test
    void shouldRejectMissingOrInvalidKey() throws Exception{

        assertEquals(400, post(null, BODY).statusCode());
        assertEquals(400, post("invalid-key", BODY).statusCode());

    }

    @Test
    void shouldPreventConcurrentDuplicateCreation() throws Exception {

        String key = UUID.randomUUID().toString();

        ExecutorService executor = Executors.newFixedThreadPool(5);

        CountDownLatch ready = new CountDownLatch(5);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<HttpResponse<String>>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < 5; i++){

                futures.add(executor.submit(() ->{

                    ready.countDown();

                    if (!start.await(10,TimeUnit.SECONDS)){
                        throw new IllegalStateException("Start barrier timed out");
                    }

                    return post(key, BODY);
                }));

            }

            assertTrue(ready.await(10,TimeUnit.SECONDS));
            start.countDown();

            int created = 0;
            int replayed = 0;

            Set<Integer> taskIds = new HashSet<>();

            for (Future<HttpResponse<String>> future : futures){

                HttpResponse<String> response = future.get(30,TimeUnit.SECONDS);

                if (response.statusCode() == 201){
                    created++;
                } else if (response.statusCode() == 200){
                    replayed++;
                } else {
                    fail("Unexpected HTTP status: " + response.statusCode());
                }

                taskIds.add(taskId(response));
            }

            assertEquals(1, created);
            assertEquals(4, replayed);
            assertEquals(1, taskIds.size());
            assertEquals(1L, countByKey(key));
        } finally {

            start.countDown();
            executor.shutdownNow();

        }
    }

    @Test
    void shouldPreserveStatusLifecycle() throws Exception{

        String key = UUID.randomUUID().toString();

        HttpResponse<String> created = post(key, BODY);

        assertEquals(201, created.statusCode());

        int id = taskId(created);

        String path = "/follow-ups/" + id;

        assertEquals(
                200,
                send("GET", path, null, null)
                        .statusCode()
        );

        HttpResponse<String> started = send(
                "PATCH",
                path + "/status",
                null,
                "{\"status\":\"IN_PROGRESS\"}"
        );

        assertEquals(200, started.statusCode());

        HttpResponse<String> completed = send(
                "PATCH",
                path + "/status",
                null,
                "{\"status\":\"COMPLETED\"}"
        );

        assertEquals(200, completed.statusCode());

        String status = JsonPath.read(completed.body(), "$.status");

        assertEquals("COMPLETED", status);

        //Reopening is prohibited
        assertEquals(
                409,
                send(
                        "PATCH",
                        path + "/status",
                        null,
                        "{\"status\":\"PENDING\"}"
                ).statusCode()
        );

        //Set an older timestamp in the test database to detect an unnecessary update reliably.
        jdbcTemplate.update(
                """
                        UPDATE follow_up_tasks
                        SET updated_at = '2025-01-01 10:00:00'
                        WHERE task_id = ?
                        """,
                id
        );

        HttpResponse<String> before = send(
                "GET", path, null, null
        );

        HttpResponse<String> repeated = send(
                "PATCH",
                path + "/status",
                null,
                "{\"status\":\"COMPLETED\"}"
        );

        assertEquals(200, repeated.statusCode());

        String beforeTimestamp = JsonPath.read(
                before.body(), "$.updatedAt"
        );

        String afterTimestamp = JsonPath.read(
                repeated.body(), "$.updatedAt"
        );

        assertEquals(
                beforeTimestamp,
                afterTimestamp
        );

        assertEquals("COMPLETED",
                jdbcTemplate.queryForObject(
                        """
                                SELECT stats
                                FROM follow_up_tasks
                                WHERE task_id = ?
                                """,
                        String.class,
                        id
                ));

        //Creation replay after the task was completed
        HttpResponse<String> replay = post(key, BODY);

        assertEquals(200, replay.statusCode());
        assertEquals(id, taskId(replay));

        String replayStatus = JsonPath.read(replay.body(), "$.status");

        assertEquals("COMPLETED", replayStatus);
        assertEquals(1L, countByKey(key));

    }

    @Test
    void shouldRejectNonexistentCustomerAtDatabaseLevel(){

        String key = UUID.randomUUID().toString();

        assertThrows(
                org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        """
                                INSERT INTO follow_up_tasks(
                                    customer_id,
                                    reason,
                                    severity,
                                    recommended_action,
                                    stats,
                                    idempotency_key
                                )
                                VALUES (?, ?, ?, ?, ?, ?)
                                """,
                        999999L,
                        "Invalid customer test",
                        "MEDIUM",
                        "CONTACT_CUSTOMER",
                        "PENDING",
                        key
                )
        );

        assertEquals(0L, countByKey(key));
    }

    @Test
    void shouldAllowMultipleFollowUpsForSameCustomer() throws Exception{

        String key1 = UUID.randomUUID().toString();
        String key2 = UUID.randomUUID().toString();

        HttpResponse<String> first = post(key1, BODY);
        HttpResponse<String> second = post(key2, BODY);

        assertEquals(201, first.statusCode());
        assertEquals(201, second.statusCode());

        assertNotEquals(taskId(first), taskId(second));

        Long count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM follow_up_tasks
                        WHERE customer_id = ?
                        AND idempotency_key IN (?, ?)
                        """,
                Long.class,
                3L,
                key1,
                key2
        );

        assertEquals(2L, count.longValue());
    }

    @Test
    void shouldRejectInvalidCreationRequestBody() throws Exception{

        String key = UUID.randomUUID().toString();

        String invalidBody = """
                    {
                        "customerId": 3,
                        "reason": "Lesson 17 validation",
                        "severity": "URGENT",
                        "recommendedAction": "CONTACT_CUSTOMER"
                    }
                """;

        HttpResponse<String> response = post(key,invalidBody);

        assertEquals(400, response.statusCode());

        String message = JsonPath.read(response.body(), "$.error");

        assertEquals(
                "Severity must be LOW, MEDIUM or HIGH.",
                message);

        assertEquals(0L, countByKey(key));

        //Malformed JSON msut also be rejected.
        HttpResponse<String> malformed = post(key, "{invalid-json");

        assertEquals(400, malformed.statusCode());
        assertEquals(0L, countByKey(key));
    }

    @Test
    void shouldRejectInvalidStatusOrMissingTask() throws Exception{

        String key = UUID.randomUUID().toString();

        HttpResponse<String> created = post(key, BODY);
        assertEquals(201, created.statusCode());

        int id = taskId(created);

        HttpResponse<String> invalidStatus = send(
                "PATCH",
                "/follow-ups/" + id + "/status",
                null,
                "{\"status\":\"INVALID\"}"
        );

        assertEquals(400, invalidStatus.statusCode());

        HttpResponse<String> missingTask = send(
                "PATCH",
                "/follow-ups/2147483647/status",
                null,
                "{\"status\":\"IN_PROGRESS\"}"
        );

        assertEquals(404, missingTask.statusCode());

        HttpResponse<String> invalidTaskId = send(
                "PATCH",
                "/follow-ups/0/status",
                null,
                "{\"status\":\"IN_PROGRESS\"}"
        );

        assertEquals(400, invalidTaskId.statusCode());

        // Confirm the valid task was not changed.
        HttpResponse<String> unchanged = send(
                "GET",
                "/follow-ups/" + id,
                null,
                null
        );

        assertEquals(200, unchanged.statusCode());

        String status = JsonPath.read(unchanged.body(),"$.status");

        assertEquals("PENDING", status);
    }

}
