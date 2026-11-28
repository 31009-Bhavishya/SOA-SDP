package com.talentsync.recruitmentservice1;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recruitment")
public class RecruitmentItemController {
    private static final Set<String> STAGES = Set.of(
            "Sourcing", "Screening", "Under Review", "Shortlisted",
            "Interview Scheduled", "Selected", "Rejected");
    private static final Set<String> INTERVIEW_STATUSES = Set.of("Scheduled", "Completed", "Cancelled", "No Show");
    private static final Set<String> INTERVIEW_TYPES = Set.of("Technical", "HR", "Managerial", "Other");

    private final RecruitmentItemRepository repository;
    private final ApplicationServiceClient applicationService;
    private final InterviewNotificationService notificationService;

    public RecruitmentItemController(
            RecruitmentItemRepository repository,
            ApplicationServiceClient applicationService,
            InterviewNotificationService notificationService) {
        this.repository = repository;
        this.applicationService = applicationService;
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<RecruitmentItem> mine(Authentication authentication) {
        return repository.findByRecruiterEmailIgnoreCaseOrderByInterviewAtAsc(authentication.getName());
    }

    @GetMapping("/mine")
    public List<RecruitmentItem> candidateInterviews(Authentication authentication) {
        return repository.findByCandidateEmailIgnoreCaseOrderByInterviewAtAsc(authentication.getName());
    }

    @PostMapping
    public ResponseEntity<?> schedule(
            @RequestBody InterviewRequest request, JwtAuthenticationToken authentication) {
        if (request == null
                || request.applicationId() == null
                || request.interviewAt() == null
                || !request.interviewAt().isAfter(LocalDateTime.now())
                || request.mode() == null
                || !Set.of("Remote", "Hybrid", "On-site").contains(request.mode())) {
            return ResponseEntity.badRequest().body(Map.of("message", "A future interview time and valid mode are required."));
        }
        if (hasText(request.interviewType()) && normalize(request.interviewType(), INTERVIEW_TYPES) == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Unsupported interview type."));
        }
        if (request.mode().equals("Remote") && !isHttpUrl(request.meetingLink())) {
            return ResponseEntity.badRequest().body(Map.of("message", "A meeting link is required for remote interviews."));
        }
        if (request.mode().equals("Hybrid") && hasText(request.meetingLink()) && !isHttpUrl(request.meetingLink())) {
            return ResponseEntity.badRequest().body(Map.of("message", "The meeting link must be a valid HTTP or HTTPS URL."));
        }
        if (request.mode().equals("On-site") && !hasText(request.location())) {
            return ResponseEntity.badRequest().body(Map.of("message", "A location is required for on-site interviews."));
        }

        String recruiterEmail = authentication.getName();
        ApplicationServiceClient.ApplicationSummary application = applicationService.getApplication(
                request.applicationId(), authentication.getToken().getTokenValue());
        if (!recruiterEmail.equalsIgnoreCase(application.recruiterEmail())) {
            throw new AccessDeniedException("Only the job's recruiter may schedule an interview.");
        }
        Optional<RecruitmentItem> existing = repository.findByApplicationIdAndRecruiterEmailIgnoreCase(
                request.applicationId(), recruiterEmail);
        if (existing.isPresent()) {
            applicationService.updateApplicationStatus(
                    request.applicationId(), "Interview Scheduled", authentication.getToken().getTokenValue());
            existing.get().notificationStatus = "NOT_SENT_DUPLICATE";
            return ResponseEntity.ok(existing.get());
        }

        RecruitmentItem interview = new RecruitmentItem();
        interview.applicationId = request.applicationId();
        interview.jobId = application.jobId();
        interview.candidateEmail = application.applicantEmail();
        interview.candidateName = application.applicantName();
        interview.recruiterEmail = recruiterEmail;
        interview.interviewerName = valueOr(
                authentication.getToken().getClaimAsString("fullName"), recruiterEmail);
        interview.companyName = valueOr(application.companyName(), "TalentSync");
        interview.jobTitle = valueOr(application.jobTitle(), "Job " + application.jobId());
        interview.interviewType = hasText(request.interviewType())
                ? normalize(request.interviewType(), INTERVIEW_TYPES)
                : "Other";
        interview.title = request.title() == null || request.title().isBlank()
                ? "Interview: " + application.applicantName()
                : request.title().trim();
        interview.department = request.department();
        interview.description = request.notes();
        interview.interviewAt = request.interviewAt();
        interview.interviewMode = request.mode();
        interview.interviewLocation = request.location();
        interview.meetingLink = request.meetingLink();
        interview.stage = "Interview Scheduled";
        interview.interviewStatus = "Scheduled";
        interview.createdAt = LocalDateTime.now();
        interview.updatedAt = interview.createdAt;

        RecruitmentItem saved = repository.save(interview);
        applicationService.updateApplicationStatus(
                request.applicationId(), "Interview Scheduled", authentication.getToken().getTokenValue());
        saved.notificationStatus = notificationService.sendScheduled(saved) ? "SENT" : "FAILED";
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}")
    public ResponseEntity<RecruitmentItem> one(@PathVariable Long id, Authentication authentication) {
        return repository.findByIdAndRecruiterEmailIgnoreCase(id, authentication.getName())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/interview")
    public ResponseEntity<?> reschedule(
            @PathVariable Long id, @RequestBody InterviewUpdate request, Authentication authentication) {
        Optional<RecruitmentItem> found = repository.findByIdAndRecruiterEmailIgnoreCase(id, authentication.getName());
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request == null
                || request.interviewAt() == null
                || !request.interviewAt().isAfter(LocalDateTime.now())
                || request.mode() == null
                || !Set.of("Remote", "Hybrid", "On-site").contains(request.mode())
                || (request.mode().equals("Remote") && !isHttpUrl(request.meetingLink()))
                || (request.mode().equals("Hybrid") && hasText(request.meetingLink())
                        && !isHttpUrl(request.meetingLink()))
                || (request.mode().equals("On-site") && !hasText(request.location()))) {
            return ResponseEntity.badRequest().body(Map.of("message", "Provide a future time and valid interview details."));
        }
        if (hasText(request.interviewType()) && normalize(request.interviewType(), INTERVIEW_TYPES) == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Unsupported interview type."));
        }
        RecruitmentItem item = found.get();
        String interviewType = hasText(request.interviewType())
                ? normalize(request.interviewType(), INTERVIEW_TYPES)
                : valueOr(item.interviewType, "Other");
        boolean changed = !Objects.equals(item.interviewAt, request.interviewAt())
                || !Objects.equals(item.interviewMode, request.mode())
                || !Objects.equals(item.interviewLocation, blankToNull(request.location()))
                || !Objects.equals(item.meetingLink, blankToNull(request.meetingLink()))
                || !Objects.equals(item.interviewType, interviewType)
                || !"Scheduled".equalsIgnoreCase(item.interviewStatus);
        item.interviewAt = request.interviewAt();
        item.interviewMode = request.mode();
        item.interviewLocation = blankToNull(request.location());
        item.meetingLink = blankToNull(request.meetingLink());
        item.interviewType = interviewType;
        item.interviewStatus = "Scheduled";
        item.updatedAt = LocalDateTime.now();
        RecruitmentItem saved = repository.save(item);
        saved.notificationStatus = changed
                ? (notificationService.sendRescheduled(saved) ? "SENT" : "FAILED")
                : "NOT_SENT_DUPLICATE";
        return ResponseEntity.ok(saved);
    }

    @PatchMapping("/{id}/stage")
    public ResponseEntity<?> updateStage(
            @PathVariable Long id, @RequestBody StageRequest request, JwtAuthenticationToken authentication) {
        Optional<RecruitmentItem> found = repository.findByIdAndRecruiterEmailIgnoreCase(id, authentication.getName());
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        String stage = normalize(request == null ? null : request.stage(), STAGES);
        if (stage == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Unsupported recruitment stage."));
        }
        RecruitmentItem item = found.get();
        item.stage = stage;
        item.updatedAt = LocalDateTime.now();
        if (Set.of("Under Review", "Shortlisted", "Interview Scheduled", "Selected", "Rejected").contains(stage)) {
            applicationService.updateApplicationStatus(
                    item.applicationId, stage, authentication.getToken().getTokenValue());
        }
        return ResponseEntity.ok(repository.save(item));
    }

    @PatchMapping("/{id}/interview-status")
    public ResponseEntity<?> updateInterviewStatus(
            @PathVariable Long id, @RequestBody InterviewStatusRequest request, Authentication authentication) {
        Optional<RecruitmentItem> found = repository.findByIdAndRecruiterEmailIgnoreCase(id, authentication.getName());
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        String status = normalize(request == null ? null : request.status(), INTERVIEW_STATUSES);
        if (status == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Unsupported interview status."));
        }
        RecruitmentItem item = found.get();
        boolean newlyCancelled = "Cancelled".equals(status)
                && !"Cancelled".equalsIgnoreCase(item.interviewStatus);
        item.interviewStatus = status;
        item.updatedAt = LocalDateTime.now();
        RecruitmentItem saved = repository.save(item);
        if ("Cancelled".equals(status)) {
            saved.notificationStatus = newlyCancelled
                    ? (notificationService.sendCancelled(saved) ? "SENT" : "FAILED")
                    : "NOT_SENT_DUPLICATE";
        }
        return ResponseEntity.ok(saved);
    }

    private static String normalize(String value, Set<String> allowed) {
        if (value == null) {
            return null;
        }
        return allowed.stream()
                .filter(status -> status.equalsIgnoreCase(value.trim().replace('_', ' ')))
                .findFirst()
                .orElse(null);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String valueOr(String value, String fallback) {
        return hasText(value) ? value.trim() : fallback;
    }

    private static String blankToNull(String value) {
        return hasText(value) ? value.trim() : null;
    }

    private static boolean isHttpUrl(String value) {
        if (!hasText(value)) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public record InterviewRequest(
            Long applicationId,
            String title,
            String department,
            String notes,
            LocalDateTime interviewAt,
            String mode,
            String location,
            String meetingLink,
            String interviewType) {
    }

    public record StageRequest(String stage) {
    }

    public record InterviewStatusRequest(String status) {
    }

    public record InterviewUpdate(
            LocalDateTime interviewAt,
            String mode,
            String location,
            String meetingLink,
            String interviewType) {
    }
}
