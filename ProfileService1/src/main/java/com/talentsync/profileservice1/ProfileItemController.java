package com.talentsync.profileservice1;

import java.time.LocalDateTime;
import java.net.URI;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profiles")
public class ProfileItemController {
    private final ProfileItemRepository repository;
    private final RecruiterApplicationClient applicationClient;

    public ProfileItemController(ProfileItemRepository repository, RecruiterApplicationClient applicationClient) {
        this.repository = repository;
        this.applicationClient = applicationClient;
    }

    @GetMapping("/me")
    public ResponseEntity<ProfileItem> mine(Authentication authentication) {
        return repository.findFirstByEmailIgnoreCase(authentication.getName())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<?> create(
            @RequestBody ProfileUpdate update, JwtAuthenticationToken authentication) {
        return saveProfile(update, authentication);
    }

    @PutMapping("/me")
    public ResponseEntity<?> update(
            @RequestBody ProfileUpdate update, JwtAuthenticationToken authentication) {
        return saveProfile(update, authentication);
    }

    @GetMapping("/{email}")
    public ResponseEntity<ProfileItem> byEmail(
            @PathVariable String email, JwtAuthenticationToken authentication) {
        if (!authentication.getName().equalsIgnoreCase(email)) {
            boolean recruiter = authentication.getAuthorities().stream()
                    .anyMatch(authority -> authority.getAuthority().equals("ROLE_RECRUITER"));
            if (!recruiter) {
                throw new AccessDeniedException("Candidates may only view their own profile.");
            }
            if (!applicationClient.hasApplicationFrom(email, authentication.getToken().getTokenValue())) {
                throw new AccessDeniedException("Recruiters may only view profiles of applicants to their jobs.");
            }
        }
        return repository.findFirstByEmailIgnoreCase(email)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<?> saveProfile(ProfileUpdate update, JwtAuthenticationToken authentication) {
        if (update == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Profile details are required."));
        }
        String fullName = update.fullName();
        if (fullName == null || fullName.isBlank()) {
            fullName = authentication.getToken().getClaimAsString("fullName");
        }
        if (fullName == null || fullName.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Full name is required."));
        }
        if (!isHttpUrl(update.resumeUrl())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Resume URL must use HTTP or HTTPS."));
        }

        Optional<ProfileItem> found = repository.findFirstByEmailIgnoreCase(authentication.getName());
        ProfileItem profile = found.orElseGet(ProfileItem::new);
        profile.fullName = fullName.trim();
        profile.email = authentication.getName();
        profile.phone = update.phone();
        profile.skills = update.skills();
        profile.headline = update.headline();
        profile.location = update.location();
        profile.experienceSummary = update.experienceSummary();
        profile.resumeUrl = update.resumeUrl();
        profile.updatedAt = LocalDateTime.now();
        boolean created = found.isEmpty();
        if (created) {
            profile.createdAt = profile.updatedAt;
        }
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
                .body(repository.save(profile));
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

    public record ProfileUpdate(
            String fullName,
            String phone,
            String skills,
            String headline,
            String location,
            String experienceSummary,
            String resumeUrl) {
    }
}
