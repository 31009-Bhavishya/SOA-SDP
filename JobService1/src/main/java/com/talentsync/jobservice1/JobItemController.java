package com.talentsync.jobservice1;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.time.LocalDate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobItemController {
    private final JobItemRepository repo;

    public JobItemController(JobItemRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<JobItem> all(
            @RequestParam Optional<String> q,
            @RequestParam Optional<String> title,
            @RequestParam Optional<String> company,
            @RequestParam Optional<String> location,
            @RequestParam Optional<String> category,
            @RequestParam Optional<String> experienceLevel,
            @RequestParam Optional<String> employmentType,
            @RequestParam Optional<String> workMode,
            @RequestParam(defaultValue = "newest") String sort) {
        Specification<JobItem> filters = Specification.where(null);
        filters = addContainsFilter(filters, "title", title);
        filters = addContainsFilter(filters, "companyName", company);
        filters = addContainsFilter(filters, "location", location);
        filters = addContainsFilter(filters, "category", category);
        filters = addContainsFilter(filters, "experienceLevel", experienceLevel);
        filters = addContainsFilter(filters, "employmentType", employmentType);
        filters = addContainsFilter(filters, "workMode", workMode);

        if (q.isPresent() && !q.get().isBlank()) {
            String pattern = "%" + q.get().trim().toLowerCase(Locale.ROOT) + "%";
            filters = filters.and((root, query, builder) -> builder.or(
                    builder.like(builder.lower(root.get("title")), pattern),
                    builder.like(builder.lower(root.get("companyName")), pattern)));
        }

        Sort ordering = switch (sort.toLowerCase(Locale.ROOT)) {
            case "salary", "salarydesc" -> Sort.by(Sort.Direction.DESC, "salaryMax");
            case "salaryasc" -> Sort.by(Sort.Direction.ASC, "salaryMin");
            default -> Sort.by(Sort.Direction.DESC, "postedAt");
        };
        return repo.findAll(filters, ordering);
    }

    @GetMapping("/mine")
    public List<JobItem> mine(Authentication authentication) {
        return repo.findByRecruiterEmailIgnoreCaseOrderByPostedAtDesc(authentication.getName());
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody JobItem job, Authentication authentication) {
        if (job == null || !isValid(job)) {
            return ResponseEntity.badRequest().body("Title, company, description, and location are required.");
        }
        job.id = null;
        job.recruiterEmail = authentication.getName();
        job.postedAt = java.time.LocalDateTime.now();
        job.demoData = false;
        if (!hasText(job.recruiterName)) {
            job.recruiterName = authentication.getName();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(job));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobItem> one(@PathVariable Long id) {
        return repo.findById(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(
            @PathVariable Long id, @RequestBody JobItem update, Authentication authentication) {
        Optional<JobItem> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        requireOwner(existing.get(), authentication);
        if (update == null || !isValid(update)) {
            return ResponseEntity.badRequest().body("Title, company, description, and location are required.");
        }
        JobItem job = existing.get();
        job.title = update.title;
        job.companyName = update.companyName;
        job.description = update.description;
        job.location = update.location;
        job.responsibilities = update.responsibilities;
        job.requiredSkills = update.requiredSkills;
        job.qualifications = update.qualifications;
        job.experienceLevel = update.experienceLevel;
        job.employmentType = update.employmentType;
        job.workMode = update.workMode;
        job.salaryMin = update.salaryMin;
        job.salaryMax = update.salaryMax;
        job.openings = update.openings;
        job.applicationDeadline = update.applicationDeadline;
        job.recruiterName = update.recruiterName;
        job.recruiterName = hasText(update.recruiterName) ? update.recruiterName : job.recruiterName;
        job.category = update.category;
        return ResponseEntity.ok(repo.save(job));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication) {
        Optional<JobItem> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        requireOwner(existing.get(), authentication);
        repo.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private static Specification<JobItem> addContainsFilter(
            Specification<JobItem> current, String property, Optional<String> value) {
        if (value.isEmpty() || value.get().isBlank()) {
            return current;
        }
        String pattern = "%" + value.get().trim().toLowerCase(Locale.ROOT) + "%";
        return current.and((root, query, builder) -> builder.like(builder.lower(root.get(property)), pattern));
    }

    private static boolean isValid(JobItem job) {
        return hasText(job.title)
                && hasText(job.companyName)
                && hasText(job.description)
                && hasText(job.location)
                && (job.salaryMin == null || job.salaryMin.signum() >= 0)
                && (job.salaryMax == null || job.salaryMax.signum() >= 0)
                && (job.salaryMin == null || job.salaryMax == null || job.salaryMin.compareTo(job.salaryMax) <= 0)
                && (job.openings == null || job.openings > 0)
                && (job.applicationDeadline == null || !job.applicationDeadline.isBefore(LocalDate.now()));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static void requireOwner(JobItem job, Authentication authentication) {
        if (!job.recruiterEmail.equalsIgnoreCase(authentication.getName())) {
            throw new AccessDeniedException("Only the recruiter who posted this job may manage it.");
        }
    }
}
