package com.talentsync.applicationservice1;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:applications-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=test-secret-key-that-is-at-least-thirty-two-bytes",
        "eureka.client.enabled=false"
})
class ApplicationItemApiTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationItemRepository repository;

    @MockBean
    private JobServiceClient jobService;

    @BeforeEach
    void clearApplications() {
        repository.deleteAll();
        when(jobService.getJob("101"))
                .thenReturn(new JobServiceClient.JobSummary(
                        "Java Developer", "Sample Company", "recruiter@example.test", "2099-12-31"));
    }

    @Test
    void servesSwaggerDocumentationWithoutAuthenticationAndKeepsApplicationApiProtected() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
        mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/applications/mine"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void preventsDuplicateApplicationsAndReturnsOnlyTheCandidatesOwnHistory() throws Exception {
        String request = """
                {"jobId":101,"coverNote":"I would love to join the team.","resumeUrl":"https://files.example.test/resume"}
                """;
        mvc.perform(post("/api/applications")
                        .with(candidate("candidate@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicantEmail").value("candidate@example.test"))
                .andExpect(jsonPath("$.status").value("Applied"));

        mvc.perform(post("/api/applications")
                        .with(candidate("candidate@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/applications/mine").with(candidate("candidate@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/applications/mine").with(candidate("another@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void allowsOnlyTheJobRecruiterToUpdateApplicationStatus() throws Exception {
        mvc.perform(post("/api/applications")
                        .with(candidate("candidate@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":101}"))
                .andExpect(status().isCreated());
        long applicationId = repository.findAll().get(0).id;

        mvc.perform(get("/api/applications/job/101").with(recruiter("other@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/applications/job/101").with(recruiter("recruiter@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(patch("/api/applications/{id}/status", applicationId)
                        .with(recruiter("other@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Rejected\"}"))
                .andExpect(status().isForbidden());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor candidate(String email) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_CANDIDATE"))
                .jwt(token -> token.subject(email).claim("fullName", "Demo Candidate"));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor recruiter(String email) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                .jwt(token -> token.subject(email));
    }
}
