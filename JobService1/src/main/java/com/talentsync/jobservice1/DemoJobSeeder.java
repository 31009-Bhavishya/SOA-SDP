package com.talentsync.jobservice1;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DemoJobSeeder implements ApplicationRunner {
    private final JobItemRepository repository;

    public DemoJobSeeder(JobItemRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        List<SeedJob> listings = List.of(
                new SeedJob("Java Developer", "Northstar Digital", "Bengaluru, India", "Software Development", "Mid-level", "Full-time", "Hybrid", 1200000, 2000000, 3, 1, "Java, Spring Boot, REST, MySQL"),
                new SeedJob("Python Developer", "Cedarwave Labs", "Pune, India", "Software Development", "Entry-level", "Full-time", "On-site", 700000, 1100000, 2, 2, "Python, Django, PostgreSQL, Git"),
                new SeedJob("Full Stack Developer", "Brightpath Systems", "Hyderabad, India", "Software Development", "Mid-level", "Full-time", "Remote", 1400000, 2400000, 2, 3, "React, Node.js, TypeScript, REST, SQL"),
                new SeedJob("Frontend Developer", "Lumenfield Studio", "Mumbai, India", "Software Development", "Entry-level", "Full-time", "Hybrid", 650000, 1050000, 2, 4, "JavaScript, HTML, CSS, React, accessibility"),
                new SeedJob("Backend Developer", "Riverstone Cloud", "Chennai, India", "Software Development", "Senior", "Full-time", "Remote", 1800000, 3000000, 2, 5, "Java, Spring, Kafka, PostgreSQL, Docker"),
                new SeedJob("React Developer", "Paperkite Commerce", "Delhi, India", "Software Development", "Mid-level", "Full-time", "Hybrid", 1100000, 1900000, 2, 6, "React, TypeScript, Redux, testing, CSS"),
                new SeedJob("Data Analyst", "Mapleline Insights", "Gurugram, India", "Data & Analytics", "Entry-level", "Full-time", "On-site", 600000, 1000000, 3, 7, "SQL, Excel, Python, Tableau, data storytelling"),
                new SeedJob("Data Scientist", "Quarry Analytics", "Bengaluru, India", "Data & Analytics", "Senior", "Full-time", "Hybrid", 2000000, 3400000, 2, 8, "Python, statistics, scikit-learn, SQL, experimentation"),
                new SeedJob("Machine Learning Engineer", "Orbit Orchard AI", "Hyderabad, India", "AI & Machine Learning", "Mid-level", "Full-time", "Remote", 1800000, 3200000, 2, 9, "Python, PyTorch, model serving, Kubernetes, MLflow"),
                new SeedJob("AI Engineer", "Kindred Intelligence", "Pune, India", "AI & Machine Learning", "Senior", "Full-time", "Hybrid", 2200000, 3800000, 2, 10, "Python, LLM APIs, retrieval systems, evaluation, cloud"),
                new SeedJob("DevOps Engineer", "Copperleaf Infrastructure", "Chennai, India", "Cloud & Infrastructure", "Mid-level", "Full-time", "Remote", 1500000, 2600000, 2, 11, "Linux, Kubernetes, Terraform, CI/CD, AWS"),
                new SeedJob("Cloud Engineer", "Bluehaven Networks", "Mumbai, India", "Cloud & Infrastructure", "Mid-level", "Full-time", "Hybrid", 1400000, 2500000, 2, 12, "AWS, Azure, networking, containers, infrastructure as code"),
                new SeedJob("Software Engineer", "Evertrail Mobility", "Bengaluru, India", "Software Development", "Entry-level", "Full-time", "On-site", 800000, 1300000, 4, 13, "Java or Python, algorithms, Git, SQL, communication"),
                new SeedJob("Cybersecurity Analyst", "Ironwood Security", "Gurugram, India", "Security", "Mid-level", "Full-time", "Hybrid", 1200000, 2100000, 2, 14, "SIEM, incident response, networking, Linux, security fundamentals"),
                new SeedJob("UI/UX Designer", "Mosaic Harbor Design", "Remote, India", "Design", "Mid-level", "Full-time", "Remote", 900000, 1600000, 1, 15, "Figma, prototyping, user research, interaction design, accessibility"),
                new SeedJob("Business Analyst", "Juniper Bridge Consulting", "Delhi, India", "Business & Operations", "Mid-level", "Full-time", "Hybrid", 950000, 1600000, 2, 16, "Requirements, SQL, process mapping, stakeholder communication"),
                new SeedJob("Database Administrator", "Stonepath Finance Tech", "Pune, India", "Data & Analytics", "Senior", "Full-time", "On-site", 1500000, 2500000, 1, 17, "MySQL, PostgreSQL, backups, performance tuning, Linux"),
                new SeedJob("QA Engineer", "Silverfern Software", "Hyderabad, India", "Quality Engineering", "Mid-level", "Full-time", "Hybrid", 900000, 1550000, 3, 18, "Test planning, Selenium, API testing, SQL, defect tracking"),
                new SeedJob("Software Tester", "Willowgrid Products", "Kochi, India", "Quality Engineering", "Entry-level", "Full-time", "On-site", 500000, 850000, 2, 19, "Manual testing, test cases, browser tools, basic SQL"),
                new SeedJob("Product Manager", "Hearthside Platforms", "Bengaluru, India", "Product", "Senior", "Full-time", "Hybrid", 2200000, 3600000, 1, 20, "Roadmaps, discovery, analytics, prioritization, communication"),
                new SeedJob("Java Developer Intern", "Cloudberry Works", "Bengaluru, India", "Software Development", "Internship", "Internship", "On-site", 180000, 300000, 2, 2, "Java fundamentals, OOP, Git, curiosity, communication"),
                new SeedJob("Python Developer Intern", "Tandem Grove Labs", "Remote, India", "Software Development", "Internship", "Internship", "Remote", 150000, 270000, 2, 3, "Python basics, scripting, Git, problem solving"),
                new SeedJob("Frontend Developer Intern", "Little Comet Digital", "Jaipur, India", "Software Development", "Internship", "Internship", "Hybrid", 150000, 260000, 2, 4, "HTML, CSS, JavaScript, React basics, Figma handoff"),
                new SeedJob("Graduate Software Engineer", "Redwood Circuitry", "Noida, India", "Software Development", "Entry-level", "Full-time", "Hybrid", 750000, 1200000, 5, 5, "Java, Python, data structures, SQL, teamwork"),
                new SeedJob("Senior Backend Engineer", "Kestrel Works", "Remote, India", "Software Development", "Senior", "Full-time", "Remote", 2600000, 4200000, 1, 6, "Java, distributed systems, Kafka, cloud, system design"),
                new SeedJob("Data Engineering Associate", "Openwater Metrics", "Mumbai, India", "Data & Analytics", "Entry-level", "Full-time", "Hybrid", 800000, 1300000, 2, 7, "Python, SQL, ETL, Airflow basics, data quality"),
                new SeedJob("Site Reliability Engineer", "Granite Peak Tech", "Pune, India", "Cloud & Infrastructure", "Senior", "Full-time", "Remote", 2100000, 3500000, 1, 8, "Kubernetes, observability, Linux, incident response, Terraform"),
                new SeedJob("Application Security Engineer", "Safeharbor Digital", "Chennai, India", "Security", "Mid-level", "Full-time", "Hybrid", 1600000, 2700000, 1, 9, "OWASP, threat modeling, code review, Python, CI/CD"),
                new SeedJob("Associate Product Analyst", "Daybreak Commerce", "Ahmedabad, India", "Product", "Entry-level", "Full-time", "On-site", 650000, 1050000, 2, 10, "SQL, dashboards, experimentation, spreadsheets, curiosity"),
                new SeedJob("QA Automation Engineer", "Meadowlark Software", "Remote, India", "Quality Engineering", "Mid-level", "Full-time", "Remote", 1100000, 1900000, 2, 11, "Playwright, JavaScript, API testing, CI, test design"));

        for (SeedJob seed : listings) {
            if (repository.existsByTitleIgnoreCaseAndCompanyNameIgnoreCase(seed.title(), seed.company())) {
                continue;
            }
            JobItem job = new JobItem();
            job.title = seed.title();
            job.companyName = seed.company();
            job.description = "Demo/sample opportunity. " + seed.title()
                    + " at " + seed.company() + " will contribute to customer-focused products in a collaborative team. "
                    + "This fictional listing is provided for TalentSync demonstration purposes.";
            job.responsibilities = "Deliver well-tested work for the " + seed.title() + " team; collaborate with product and engineering colleagues; document decisions and progress; contribute to code or work-quality reviews.";
            job.requiredSkills = seed.skills();
            job.qualifications = "Relevant degree, diploma, or equivalent practical experience. Demonstrated interest in " + seed.title()
                    + " and clear written and verbal communication. This is a fictional sample listing.";
            job.experienceLevel = seed.level();
            job.employmentType = seed.employmentType();
            job.workMode = seed.workMode();
            job.location = seed.location();
            job.salaryMin = BigDecimal.valueOf(seed.salaryMin());
            job.salaryMax = BigDecimal.valueOf(seed.salaryMax());
            job.openings = seed.openings();
            job.applicationDeadline = today.plusDays(30);
            job.postedAt = now.minusDays(seed.daysAgo());
            job.recruiterName = "TalentSync Demo Recruiting";
            job.recruiterEmail = "demo-recruiter@talentsync.example";
            job.category = seed.category();
            job.demoData = true;
            repository.save(job);
        }
    }

    private record SeedJob(
            String title,
            String company,
            String location,
            String category,
            String level,
            String employmentType,
            String workMode,
            long salaryMin,
            long salaryMax,
            int openings,
            int daysAgo,
            String skills) {
    }
}
