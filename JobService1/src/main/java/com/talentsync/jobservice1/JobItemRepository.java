package com.talentsync.jobservice1;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;

public interface JobItemRepository extends JpaRepository<JobItem, Long>, JpaSpecificationExecutor<JobItem> {
    boolean existsByTitleIgnoreCaseAndCompanyNameIgnoreCase(String title, String companyName);
    List<JobItem> findByRecruiterEmailIgnoreCaseOrderByPostedAtDesc(String recruiterEmail);
}
