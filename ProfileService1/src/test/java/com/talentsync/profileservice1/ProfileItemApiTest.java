package com.talentsync.profileservice1;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.when;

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

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:profiles-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=test-secret-key-that-is-at-least-thirty-two-bytes",
        "eureka.client.enabled=false"
})
class ProfileItemApiTest {
    @Autowired
    private MockMvc mvc;

    @MockBean
    private RecruiterApplicationClient applicationClient;

    @BeforeEach
    void noRecruiterApplication() {
        when(applicationClient.hasApplicationFrom("another@example.test", "token")).thenReturn(false);
    }

    @Test
    void servesSwaggerDocumentationWithoutAuthentication() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
        mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void candidateCanCreateAndReadOnlyTheirOwnProfile() throws Exception {
        mvc.perform(put("/api/profiles/me")
                        .with(candidate("candidate@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Sample Candidate","skills":"Java, SQL",
                                 "headline":"Backend developer","location":"Remote"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("candidate@example.test"))
                .andExpect(jsonPath("$.skills").value("Java, SQL"));

        mvc.perform(get("/api/profiles/candidate@example.test").with(candidate("candidate@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Sample Candidate"));
        mvc.perform(get("/api/profiles/another@example.test").with(candidate("candidate@example.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void currentProfileEndpointRequiresAuthenticationAndReturnsTheCandidateProfile() throws Exception {
        String email = "profile-me@example.test";
        mvc.perform(get("/api/profiles/me"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/profiles/me").with(candidate(email)))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/profiles/me")
                        .with(candidate(email))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Profile Me\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/profiles/me").with(candidate(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Profile Me"));
    }

    @Test
    void recruiterCanReadOnlyAnApplicantToTheirOwnJobs() throws Exception {
        mvc.perform(put("/api/profiles/me")
                        .with(candidate("another@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Applicant\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/profiles/another@example.test").with(recruiter()))
                .andExpect(status().isForbidden());

        when(applicationClient.hasApplicationFrom("another@example.test", "token")).thenReturn(true);
        mvc.perform(get("/api/profiles/another@example.test").with(recruiter()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("another@example.test"));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor candidate(String email) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_CANDIDATE"))
                .jwt(token -> token.subject(email).claim("fullName", "Sample Candidate"));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor recruiter() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                .jwt(token -> token.subject("recruiter@example.test"));
    }
}
