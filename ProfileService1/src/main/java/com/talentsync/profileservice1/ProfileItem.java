package com.talentsync.profileservice1;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "profiles")
public class ProfileItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "field1", length = 255)
    public String fullName;

    @Column(name = "field2", length = 255)
    public String email;

    @Column(name = "field3", length = 3000)
    public String phone;

    @Column(name = "field4", length = 2000)
    public String skills;

    @Column(length = 255)
    public String headline;

    @Column(length = 255)
    public String location;

    @Column(length = 3000)
    public String experienceSummary;

    @Column(length = 1000)
    public String resumeUrl;

    public LocalDateTime createdAt = LocalDateTime.now();

    public LocalDateTime updatedAt = LocalDateTime.now();
}
