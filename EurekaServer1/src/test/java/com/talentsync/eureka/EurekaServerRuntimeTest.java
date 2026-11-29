package com.talentsync.eureka;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class EurekaServerRuntimeTest {
    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void servesTheEurekaDashboardAndHealthEndpoint() {
        var dashboard = restTemplate.getForEntity("/", String.class);
        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(dashboard.getHeaders().getContentType()).isNotNull();
        assertThat(MediaType.TEXT_HTML.isCompatibleWith(dashboard.getHeaders().getContentType())).isTrue();
        assertThat(dashboard.getBody()).containsIgnoringCase("eureka");

        var health = restTemplate.getForEntity("/actuator/health", String.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getBody()).contains("\"status\":\"UP\"");
    }
}
