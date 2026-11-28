package com.talentsync.recruitmentservice1;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;

@Entity
@Table(name = "recruitment_records")
public class RecruitmentItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "field1", length = 255)
    public String title;

    @Column(name = "field2", length = 255)
    public String department;

    @Column(name = "field3", length = 3000)
    public String description;

    @Column(name = "field4", length = 255)
    public String stage = "Interview Scheduled";

    public Long applicationId;

    @Column(length = 255)
    public String jobId;

    @Column(length = 255)
    public String candidateEmail;

    @Column(length = 255)
    public String recruiterEmail;

    @Column(length = 255)
    public String candidateName;

    @Column(length = 255)
    public String companyName;

    @Column(length = 255)
    public String jobTitle;

    @Column(length = 255)
    public String interviewerName;

    @Column(length = 40)
    public String interviewType;

    public LocalDateTime interviewAt;

    @Column(length = 40)
    public String interviewMode;

    @Column(length = 500)
    public String interviewLocation;

    @Column(length = 1000)
    public String meetingLink;

    @Column(length = 40)
    public String interviewStatus = "Scheduled";

    public LocalDateTime createdAt = LocalDateTime.now();

    public LocalDateTime updatedAt = LocalDateTime.now();

    @Transient
    public String notificationStatus;
}
