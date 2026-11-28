package com.talentsync.jobservice1;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(DemoJobSeeder.class)
class DemoJobSeederTest {
    @Autowired
    private JobItemRepository repository;

    @Autowired
    private DemoJobSeeder seeder;

    @Test
    void seedsAtLeastThirtyCompleteDemoListingsOnlyOnce() throws Exception {
        ApplicationArguments arguments = new DefaultApplicationArguments(new String[0]);

        seeder.run(arguments);
        seeder.run(arguments);

        assertThat(repository.count()).isEqualTo(30);
        assertThat(repository.findAll())
                .allSatisfy(job -> {
                    assertThat(job.demoData).isTrue();
                    assertThat(job.title).isNotBlank();
                    assertThat(job.companyName).isNotBlank();
                    assertThat(job.description).contains("Demo");
                    assertThat(job.responsibilities).isNotBlank();
                    assertThat(job.requiredSkills).isNotBlank();
                    assertThat(job.qualifications).isNotBlank();
                    assertThat(job.applicationDeadline).isNotNull();
                    assertThat(job.recruiterEmail).endsWith("@talentsync.example");
                });
    }

    @Test
    void storesTheRequestedRoleCategoriesAndEmploymentTypes() throws Exception {
        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(repository.findAll())
                .extracting(job -> job.title)
                .contains("Java Developer", "Python Developer", "Full Stack Developer",
                        "Machine Learning Engineer", "Cybersecurity Analyst", "Product Manager");
        assertThat(repository.findAll())
                .extracting(job -> job.employmentType)
                .contains("Internship");
    }
}
