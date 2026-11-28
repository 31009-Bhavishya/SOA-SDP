package com.talentsync.applicationservice1;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationItemRepository extends JpaRepository<ApplicationItem, Long> {
    boolean existsByJobIdAndApplicantEmailIgnoreCase(String jobId, String applicantEmail);

    List<ApplicationItem> findByApplicantEmailIgnoreCaseOrderByCreatedAtDesc(String applicantEmail);

    List<ApplicationItem> findByJobIdAndRecruiterEmailIgnoreCaseOrderByCreatedAtDesc(
            String jobId, String recruiterEmail);

    List<ApplicationItem> findByApplicantEmailIgnoreCaseAndRecruiterEmailIgnoreCaseOrderByCreatedAtDesc(
            String applicantEmail, String recruiterEmail);

    Optional<ApplicationItem> findByIdAndApplicantEmailIgnoreCase(Long id, String applicantEmail);
}
