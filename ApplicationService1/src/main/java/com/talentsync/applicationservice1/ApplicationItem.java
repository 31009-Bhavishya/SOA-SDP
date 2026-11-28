package com.talentsync.applicationservice1;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_applications")
public class ApplicationItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "field1", length = 255)
    public String jobId;

    @Column(name = "field2", length = 255)
    public String applicantEmail;

    @Column(name = "field3", length = 3000)
    public String coverNote;

    @Column(name = "field4", length = 255)
    public String status = "Applied";

    @Column(length = 255)
    public String applicantName;

    @Column(length = 255)
    public String jobTitle;

    @Column(length = 255)
    public String companyName;

    @Column(length = 255)
    public String recruiterEmail;

    @Column(length = 1000)
    public String resumeUrl;

    public LocalDateTime createdAt = LocalDateTime.now();

    public LocalDateTime updatedAt = LocalDateTime.now();
}
