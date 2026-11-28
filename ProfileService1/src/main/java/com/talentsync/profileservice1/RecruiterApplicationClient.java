package com.talentsync.profileservice1;

import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class RecruiterApplicationClient {
    private final RestTemplate restTemplate;

    public RecruiterApplicationClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public boolean hasApplicationFrom(String email, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        try {
            ResponseEntity<List<Map<String, Object>>> response = restTemplate.exchange(
                    "http://application-service/api/applications/applicant/{email}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {
                    },
                    email);
            return response.getBody() != null && !response.getBody().isEmpty();
        } catch (RestClientException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Application service is unavailable.");
        }
    }
}
