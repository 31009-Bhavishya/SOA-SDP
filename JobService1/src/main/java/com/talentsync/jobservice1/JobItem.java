package com.talentsync.jobservice1;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "jobs")
public class JobItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "field1", length = 255)
    public String title;

    @Column(name = "field2", length = 255)
    public String companyName;

    @Column(name = "field3", length = 3000)
    public String description;

    @Column(name = "field4", length = 255)
    public String location;

    @Column(length = 4000)
    public String responsibilities;

    @Column(length = 2000)
    public String requiredSkills;

    @Column(length = 2000)
    public String qualifications;

    @Column(length = 80)
    public String experienceLevel;

    @Column(length = 80)
    public String employmentType;

    @Column(length = 40)
    public String workMode;

    @Column(precision = 12, scale = 2)
    public BigDecimal salaryMin;

    @Column(precision = 12, scale = 2)
    public BigDecimal salaryMax;

    public Integer openings;

    public LocalDate applicationDeadline;

    public LocalDateTime postedAt = LocalDateTime.now();

    @Column(length = 160)
    public String recruiterName;

    @Column(length = 255)
    public String recruiterEmail;

    @Column(length = 100)
    public String category;

    public boolean demoData;
}
