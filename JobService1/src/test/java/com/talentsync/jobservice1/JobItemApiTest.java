package com.talentsync.jobservice1;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:job-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=test-secret-key-that-is-at-least-thirty-two-bytes",
        "eureka.client.enabled=false"
})
class JobItemApiTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobItemRepository repository;

    @Test
    void servesSwaggerDocumentationWithoutAuthenticationAndKeepsJobCreationProtected() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
        mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void searchesAndManagesJobsThroughTheRestApi() throws Exception {
        mvc.perform(get("/api/jobs").param("q", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/jobs")
                        .param("title", "Java")
                        .param("location", "Bengaluru")
                        .param("experienceLevel", "Mid-level")
                        .param("sort", "salarydesc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Java Developer"));

        String job = """
                {
                  "title":"Platform Engineer",
                  "companyName":"Sample Company",
                  "description":"Demo sample opportunity for API validation.",
                  "location":"Remote, India",
                  "responsibilities":"Build reliable services.",
                  "requiredSkills":"Java, Spring",
                  "qualifications":"Relevant experience.",
                  "experienceLevel":"Mid-level",
                  "employmentType":"Full-time",
                  "workMode":"Remote",
                  "salaryMin":1000000,
                  "salaryMax":1600000,
                  "openings":1,
                  "applicationDeadline":"2030-12-31",
                  "recruiterName":"Demo Recruiter",
                  "recruiterEmail":"api-test@talentsync.example",
                  "category":"Cloud & Infrastructure",
                  "demoData":true
                }
                """;

        String created = mvc.perform(post("/api/jobs")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                                .jwt(token -> token.subject("api-test@talentsync.example")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(job))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Platform Engineer"))
                .andExpect(jsonPath("$.demoData").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(created).get("id").asLong();

        mvc.perform(put("/api/jobs/{id}", id)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                                .jwt(token -> token.subject("api-test@talentsync.example")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(job.replace("Platform Engineer", "Updated Platform Engineer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Platform Engineer"));

        mvc.perform(delete("/api/jobs/{id}", id)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                                .jwt(token -> token.subject("api-test@talentsync.example"))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/jobs/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsJobCreationWhenRequiredFieldsAreMissing() throws Exception {
        mvc.perform(post("/api/jobs")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                                .jwt(token -> token.subject("api-test@talentsync.example")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Incomplete\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void preservesRecruiterNameWhenUpdatingAListingWithoutOne() throws Exception {
        String initialJob = """
                {"title":"Owned Role","companyName":"Sample Company",
                 "description":"A valid role.","location":"Remote",
                 "recruiterName":"Morgan Recruiter"}
                """;
        String update = """
                {"title":"Updated Owned Role","companyName":"Sample Company",
                 "description":"An updated role.","location":"Remote"}
                """;

        String created = mvc.perform(post("/api/jobs")
                        .with(recruiter("owner@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initialJob))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(created).get("id").asLong();

        mvc.perform(put("/api/jobs/{id}", id)
                        .with(recruiter("owner@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recruiterName").value("Morgan Recruiter"));
    }

    @Test
    void requiresRecruiterAuthorizationToCreateJobs() throws Exception {
        mvc.perform(post("/api/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void recruitersCanManageOnlyTheirOwnListings() throws Exception {
        String job = """
                {"title":"Owned Role","companyName":"Ownership Test",
                 "description":"A valid role.","location":"Remote",
                 "recruiterEmail":"forged@example.test"}
                """;
        mvc.perform(post("/api/jobs")
                        .with(recruiter("owner@example.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(job))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recruiterEmail").value("owner@example.test"));
        long id = repository.findAll().stream()
                .filter(item -> item.title.equals("Owned Role"))
                .findFirst().orElseThrow().id;

        mvc.perform(delete("/api/jobs/{id}", id).with(recruiter("other@example.test")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/jobs/mine").with(recruiter("other@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/jobs/mine").with(recruiter("owner@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor recruiter(String email) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                .jwt(token -> token.subject(email));
    }
}
