package tn.station.ski.pistes;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.location=optional:classpath:/skim-mysql-it.yml", "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.mvc.problemdetails.enabled=true"
})
class PisteMysqlIT {
    private static final String PISTES = "/api/v1/pistes";
    private static final String BODY = """
            {"namePiste":"Test Sprint 1","color":"RED","length":780,"slope":18}
            """;

    @DynamicPropertySource
    static void isolatedMysql(DynamicPropertyRegistry properties) {
        String url = System.getenv("SKIM_TEST_JDBC_URL");
        if (url == null || !url.matches("jdbc:mysql://(?:127\\.0\\.0\\.1|localhost):[0-9]+/skim_pistes_test(?:\\?.*)?")) {
            throw new IllegalStateException("SKIM_TEST_JDBC_URL doit désigner la base locale skim_pistes_test.");
        }
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("SKIM_TEST_DB_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("SKIM_TEST_DB_PASSWORD"));
    }

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void createsListsReadsAndArchivesAnActualMysqlRow() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("skim_pistes_test");
        assertThat(jdbc.queryForObject("SELECT VERSION()", String.class)).startsWith("8.");
        var created = send("POST", PISTES, BODY);
        assertThat(created.statusCode()).isEqualTo(201);
        Number id = JsonPath.read(created.body(), "$.id");
        String location = PISTES + "/" + id;
        try {
            assertThat(created.headers().firstValue("Location")).contains(location);
            assertThat(jdbc.queryForObject("SELECT color FROM piste WHERE num_piste = ?", String.class, id)).isEqualTo("RED");
            assertThat(send("GET", location, null).body()).contains("Test Sprint 1");
            Number active = JsonPath.read(send("GET", PISTES, null).body(), "$.total");

            assertThat(send("DELETE", location, null).statusCode()).isEqualTo(204);
            assertThat(jdbc.queryForObject("SELECT archived FROM piste WHERE num_piste = ?", Boolean.class, id)).isTrue();
            var read = send("GET", location, null);
            assertThat(read.statusCode()).isEqualTo(200);
            assertThat((Boolean) JsonPath.read(read.body(), "$.archived")).isTrue();
            Number remaining = JsonPath.read(send("GET", PISTES, null).body(), "$.total");
            assertThat(remaining.longValue()).isEqualTo(active.longValue() - 1);
        } finally {
            jdbc.update("DELETE FROM piste WHERE num_piste = ?", id);
        }
    }

    @Test
    void rejectsInvalidInputWithoutWritingToMysql() throws Exception {
        Long before = jdbc.queryForObject("SELECT COUNT(*) FROM piste", Long.class);
        var invalid = send("POST", PISTES, BODY.replace("780", "-1"));
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(invalid.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        assertThat(send("GET", PISTES + "?page=-1", null).statusCode()).isEqualTo(400);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM piste", Long.class)).isEqualTo(before);
    }

    @Test
    void documentsTheApiAndReturnsNotFoundForUnknownIds() throws Exception {
        var api = send("GET", "/v3/api-docs", null);
        assertThat(api.statusCode()).isEqualTo(200);
        assertThat(api.body()).contains("\"/api/v1/pistes\"");
        assertThat(send("GET", PISTES + "/" + Long.MAX_VALUE, null).statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(8));
        if (body != null) request.header("Content-Type", "application/json");
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
