package com.talentsync.authservice1;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=test-secret-key-that-is-at-least-thirty-two-bytes",
        "eureka.client.enabled=false"
})
class AuthControllerTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepo users;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void servesSwaggerDocumentationWithoutAuthentication() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
        mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/private"))
                .andExpect(status().isForbidden());
    }

    @Test
    void registersHashesPasswordsAndIssuesSignedJwtOnLogin() throws Exception {
        String email = "candidate@example.test";
        String password = "correct-horse-battery";

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Sample Candidate","email":"candidate@example.test",
                                 "password":"correct-horse-battery","role":"candidate"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CANDIDATE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        UserAccount saved = users.findByEmail(email).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(saved.passwordHash)
                .isNotEqualTo(password)
                .startsWith("$2");

        String login = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"candidate@example.test","password":"correct-horse-battery"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(not(emptyOrNullString())))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("CANDIDATE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String token = new com.fasterxml.jackson.databind.ObjectMapper().readTree(login).get("token").asText();
        Jwt decoded = jwtDecoder.decode(token);
        org.assertj.core.api.Assertions.assertThat(decoded.getSubject()).isEqualTo(email);
        org.assertj.core.api.Assertions.assertThat(decoded.getClaimAsStringList("roles")).containsExactly("CANDIDATE");
    }

    @Test
    void rejectsUnsupportedRolesAndDuplicateAccounts() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Admin","email":"admin@example.test",
                                 "password":"correct-horse-battery","role":"ADMIN"}
                                """))
                .andExpect(status().isBadRequest());

        String candidate = """
                {"fullName":"Candidate","email":"candidate2@example.test",
                 "password":"correct-horse-battery","role":"CANDIDATE"}
                """;
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(candidate))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(candidate))
                .andExpect(status().isConflict());
    }
}
