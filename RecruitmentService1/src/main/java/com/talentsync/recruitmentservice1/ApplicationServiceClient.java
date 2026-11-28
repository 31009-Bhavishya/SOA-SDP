package com.talentsync.recruitmentservice1;

import java.util.Map;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApplicationServiceClient {
    private final RestTemplate restTemplate;

    public ApplicationServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public ApplicationSummary getApplication(Long applicationId, String token) {
        try {
            Map<?, ?> application = restTemplate.exchange(
                    "http://application-service/api/applications/{id}",
                    HttpMethod.GET,
                    new HttpEntity<>(authorization(token)),
                    Map.class,
                    applicationId).getBody();
            if (application == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found.");
            }
            return new ApplicationSummary(
                    text(application.get("jobId")),
                    text(application.get("applicantEmail")),
                    text(application.get("applicantName")),
                    text(application.get("recruiterEmail")),
                    text(application.get("jobTitle")),
                    text(application.get("companyName")));
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found.");
        } catch (HttpClientErrorException.Forbidden e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Application does not belong to this recruiter.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Application service is unavailable.");
        }
    }

    public void updateApplicationStatus(Long applicationId, String status, String token) {
        try {
            restTemplate.exchange(
                    "http://application-service/api/applications/{id}/status",
                    HttpMethod.PATCH,
                    new HttpEntity<>(Map.of("status", status), authorization(token)),
                    Map.class,
                    applicationId);
        } catch (HttpClientErrorException e) {
            throw new ResponseStatusException(
                    e.getStatusCode(), "Application service rejected the status update.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Could not synchronize the application status.");
        }
    }

    private static HttpHeaders authorization(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    public record ApplicationSummary(
            String jobId,
            String applicantEmail,
            String applicantName,
            String recruiterEmail,
            String jobTitle,
            String companyName) {
    }
}
