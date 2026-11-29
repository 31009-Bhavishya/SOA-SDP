package com.talentsync.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "CORS_ALLOWED_ORIGIN_1=http://localhost:5173",
        "CORS_ALLOWED_ORIGIN_2=http://localhost:5174",
        "CORS_ALLOWED_ORIGIN_3=http://127.0.0.1:5173",
        "CORS_ALLOWED_ORIGIN_4=http://127.0.0.1:5174"
})
class ApiGatewayRuntimeTest {
    @LocalServerPort
    private int port;

    private WebTestClient webTestClient;

    @Autowired
    private RouteLocator routeLocator;

    @BeforeEach
    void createWebTestClient() {
        webTestClient = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @Test
    void registersRoutesForEveryMicroservice() {
        List<String> routeIds = routeLocator.getRoutes()
                .map(Route::getId)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(routeIds).containsExactlyInAnyOrder(
                "auth-service",
                "job-service",
                "application-service",
                "recruitment-service",
                "profile-service");
    }

    @Test
    void allowsCorsForTheConfiguredFrontendOrigin() {
        String origin = "http://127.0.0.1:5174";

        webTestClient.options()
                .uri("/api/jobs")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin)
                .expectHeader().valueMatches(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "(?i).*GET.*")
                .expectHeader().valueMatches(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "(?i).*authorization.*");
    }

    @Test
    void rejectsCorsRequestsFromUnconfiguredOrigins() {
        webTestClient.options()
                .uri("/api/jobs")
                .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isForbidden();
    }
}
