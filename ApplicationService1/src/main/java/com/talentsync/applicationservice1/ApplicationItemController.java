package com.talentsync.applicationservice1;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.net.URI;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/applications")
public class ApplicationItemController {
    private static final Set<String> STATUSES = Set.of(
            "Applied", "Under Review", "Shortlisted", "Interview Scheduled", "Selected", "Rejected");

    private final ApplicationItemRepository repository;
    private final JobServiceClient jobService;

    public ApplicationItemController(ApplicationItemRepository repository, JobServiceClient jobService) {
        this.repository = repository;
        this.jobService = jobService;
    }

    @PostMapping
    public ResponseEntity<?> apply(@RequestBody ApplyRequest request, JwtAuthenticationToken authentication) {
        if (request == null || request.jobId() == null || request.jobId() <= 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "A valid jobId is required."));
        }
        if (!isHttpUrl(request.resumeUrl())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Resume URL must use HTTP or HTTPS."));
        }
        String applicantEmail = authentication.getName();
        String jobId = request.jobId().toString();
        if (repository.existsByJobIdAndApplicantEmailIgnoreCase(jobId, applicantEmail)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "You have already applied for this job."));
        }

        JobServiceClient.JobSummary job = jobService.getJob(jobId);
        if (!job.applicationDeadline().isBlank()
                && LocalDate.parse(job.applicationDeadline()).isBefore(LocalDate.now())) {
            return ResponseEntity.status(HttpStatus.GONE).body(Map.of("message", "The application deadline has passed."));
        }

        ApplicationItem application = new ApplicationItem();
        application.jobId = jobId;
        application.jobTitle = job.title();
        application.companyName = job.companyName();
        application.applicantEmail = applicantEmail;
        application.applicantName = authentication.getToken().getClaimAsString("fullName");
        application.recruiterEmail = job.recruiterEmail();
        application.coverNote = request.coverNote();
        application.resumeUrl = request.resumeUrl();
        application.status = "Applied";
        application.createdAt = LocalDateTime.now();
        application.updatedAt = application.createdAt;
        return ResponseEntity.status(HttpStatus.CREATED).body(repository.save(application));
    }

    @GetMapping("/mine")
    public java.util.List<ApplicationItem> mine(Authentication authentication) {
        return repository.findByApplicantEmailIgnoreCaseOrderByCreatedAtDesc(authentication.getName());
    }

    @GetMapping("/job/{jobId}")
    public java.util.List<ApplicationItem> forJob(@PathVariable String jobId, Authentication authentication) {
        return repository.findByJobIdAndRecruiterEmailIgnoreCaseOrderByCreatedAtDesc(jobId, authentication.getName());
    }

    @GetMapping("/applicant/{email}")
    public java.util.List<ApplicationItem> forApplicant(
            @PathVariable String email, Authentication authentication) {
        return repository.findByApplicantEmailIgnoreCaseAndRecruiterEmailIgnoreCaseOrderByCreatedAtDesc(
                email, authentication.getName());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApplicationItem> one(@PathVariable Long id, Authentication authentication) {
        Optional<ApplicationItem> found = repository.findById(id);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ApplicationItem application = found.get();
        requireOwner(application, authentication);
        return ResponseEntity.ok(application);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable Long id, @RequestBody StatusRequest request, Authentication authentication) {
        Optional<ApplicationItem> found = repository.findById(id);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ApplicationItem application = found.get();
        if (application.recruiterEmail == null
                || !application.recruiterEmail.equalsIgnoreCase(authentication.getName())) {
            throw new AccessDeniedException("Only the recruiter for this job may update the application.");
        }
        String status = normalizeStatus(request == null ? null : request.status());
        if (status == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Unsupported application status."));
        }
        application.status = status;
        application.updatedAt = LocalDateTime.now();
        return ResponseEntity.ok(repository.save(application));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> withdraw(@PathVariable Long id, Authentication authentication) {
        Optional<ApplicationItem> found = repository.findByIdAndApplicantEmailIgnoreCase(id, authentication.getName());
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ApplicationItem application = found.get();
        if (!Set.of("Applied", "Under Review").contains(application.status)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "This application can no longer be withdrawn."));
        }
        application.status = "Withdrawn";
        application.updatedAt = LocalDateTime.now();
        return ResponseEntity.ok(repository.save(application));
    }

    private static String normalizeStatus(String status) {
        if (status == null) {
            return null;
        }
        return STATUSES.stream()
                .filter(allowed -> allowed.equalsIgnoreCase(status.trim().replace('_', ' ')))
                .findFirst()
                .orElse(null);
    }

    private static void requireOwner(ApplicationItem application, Authentication authentication) {
        if (!application.applicantEmail.equalsIgnoreCase(authentication.getName())
                && (application.recruiterEmail == null
                        || !application.recruiterEmail.equalsIgnoreCase(authentication.getName()))) {
            throw new AccessDeniedException("Only the applicant or the job's recruiter may view this application.");
        }
    }

    private static boolean isHttpUrl(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public record ApplyRequest(Long jobId, String coverNote, String resumeUrl) {
    }

    public record StatusRequest(String status) {
    }
}
