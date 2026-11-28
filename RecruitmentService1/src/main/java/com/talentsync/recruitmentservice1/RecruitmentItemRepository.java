package com.talentsync.recruitmentservice1;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruitmentItemRepository extends JpaRepository<RecruitmentItem, Long> {
    List<RecruitmentItem> findByRecruiterEmailIgnoreCaseOrderByInterviewAtAsc(String recruiterEmail);

    List<RecruitmentItem> findByCandidateEmailIgnoreCaseOrderByInterviewAtAsc(String candidateEmail);

    Optional<RecruitmentItem> findByIdAndRecruiterEmailIgnoreCase(Long id, String recruiterEmail);

    Optional<RecruitmentItem> findByApplicationIdAndRecruiterEmailIgnoreCase(
            Long applicationId, String recruiterEmail);
}
