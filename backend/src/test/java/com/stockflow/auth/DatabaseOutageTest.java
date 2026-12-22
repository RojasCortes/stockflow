package com.stockflow.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.stockflow.IntegrationTest;
import com.stockflow.TestcontainersConfig;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Needs a real server: MockMvc does not forward failures to the error page. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "stockflow.demo.enabled=false",
        "stockflow.security.jwt-secret=dGVzdC1vbmx5LXNpZ25pbmcta2V5LTAxMjM0NTY3ODk=",
        "stockflow.bootstrap-admin.name=Test Admin",
        "stockflow.bootstrap-admin.email=" + IntegrationTest.ADMIN_EMAIL,
        "stockflow.bootstrap-admin.password=" + IntegrationTest.ADMIN_PASSWORD,
        "spring.datasource.hikari.connection-timeout=1000",
})
@Import(TestcontainersConfig.class)
@DirtiesContext
class DatabaseOutageTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private PostgreSQLContainer postgres;

    /** The web app signs people out on a 401, so an outage must never look like one. */
    @Test
    void outageIsAServerErrorAndNotAnExpiredSession() throws Exception {
        String credentials = "{\"email\":\"%s\",\"password\":\"%s\"}"
                .formatted(IntegrationTest.ADMIN_EMAIL, IntegrationTest.ADMIN_PASSWORD);
        String login = http.send(request("/api/auth/login")
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(credentials)).build(), BodyHandlers.ofString()).body();
        String token = JsonPath.read(login, "$.accessToken");
        assertThat(currentUser(token).statusCode()).isEqualTo(200);

        postgres.stop();

        assertThat(currentUser(token).statusCode()).isEqualTo(500);
    }

    private HttpResponse<String> currentUser(String token) throws Exception {
        return http.send(request("/api/auth/me").header("Authorization", "Bearer " + token).build(),
                BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }
}
