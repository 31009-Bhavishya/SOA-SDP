package com.talentsync.applicationservice1;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class JobServiceClient {
    private final RestTemplate restTemplate;

    public JobServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public JobSummary getJob(String id) {
        try {
            Map<?, ?> job = restTemplate.getForObject("http://job-service/api/jobs/{id}", Map.class, id);
            if (job == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found.");
            }
            JobSummary summary = new JobSummary(
                    stringValue(job.get("title")),
                    stringValue(job.get("companyName")),
                    stringValue(job.get("recruiterEmail")),
                    stringValue(job.get("applicationDeadline")));
            if (summary.title().isBlank() || summary.recruiterEmail().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "This job listing is not linked to an active recruiter account.");
            }
            return summary;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Job service is unavailable.");
        }
    }

    private static String stringValue(Object value) {
        return value == null ? "" : value.toString();
    }

    public record JobSummary(String title, String companyName, String recruiterEmail, String applicationDeadline) {
    }
}
