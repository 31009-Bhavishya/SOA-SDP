package com.talentsync.recruitmentservice1;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:recruitment-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=test-secret-key-that-is-at-least-thirty-two-bytes",
        "spring.mail.host=smtp.example.test",
        "spring.mail.port=2525",
        "app.mail.from=notifications@example.test",
        "eureka.client.enabled=false"
})
class RecruitmentItemApiTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private RecruitmentItemRepository repository;

    @MockBean
    private ApplicationServiceClient applicationService;

    @MockBean
    private JavaMailSender mailSender;

    @BeforeEach
    void clearInterviews() {
        repository.deleteAll();
        when(applicationService.getApplication(77L, "token"))
                .thenReturn(new ApplicationServiceClient.ApplicationSummary(
                        "21",
                        "candidate@example.test",
                        "Demo Candidate",
                        "recruiter@example.test",
                        "Senior Java Developer",
                        "Northstar Analytics"));
        when(mailSender.createMimeMessage()).thenAnswer(invocation ->
                new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void servesSwaggerDocumentationWithoutAuthenticationAndKeepsRecruitmentApiProtected() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
        mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/recruitment"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void schedulesAnInterviewForAnOwnedApplicationAndUpdatesApplicationStatus() throws Exception {
        String scheduleBody = """
                {"applicationId":77,"interviewAt":"2099-12-20T10:30:00",
                 "mode":"Remote","meetingLink":"https://meet.example.test/session",
                 "title":"Engineering interview","interviewType":"Technical",
                 "notes":"Bring a portfolio"}
                """;
        doAnswer(invocation -> {
            assertEquals(1, repository.count());
            return null;
        }).when(mailSender).send(any(MimeMessage.class));

        mvc.perform(post("/api/recruitment")
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.candidateEmail").value("candidate@example.test"))
                .andExpect(jsonPath("$.interviewStatus").value("Scheduled"))
                .andExpect(jsonPath("$.stage").value("Interview Scheduled"))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"));

        mvc.perform(post("/api/recruitment")
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationStatus").value("NOT_SENT_DUPLICATE"));

        var mailCaptor = org.mockito.ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        MimeMessage scheduledEmail = mailCaptor.getValue();
        assertEquals("candidate@example.test",
                ((InternetAddress) scheduledEmail.getAllRecipients()[0]).getAddress());
        assertEquals("Interview Scheduled – Northstar Analytics | TalentSync", scheduledEmail.getSubject());
        String emailHtml = scheduledEmail.getContent().toString();
        assertTrue(emailHtml.contains("Demo Candidate"));
        assertTrue(emailHtml.contains("Senior Java Developer"));
        assertTrue(emailHtml.contains("Technical"));
        assertTrue(emailHtml.contains("Morgan Recruiter"));
        assertTrue(emailHtml.contains("https://meet.example.test/session"));
        assertTrue(emailHtml.contains("Bring a portfolio"));

        verify(applicationService, times(2)).updateApplicationStatus(77L, "Interview Scheduled", "token");
        long id = repository.findAll().get(0).id;
        mvc.perform(get("/api/recruitment").with(recruiter()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/recruitment/mine").with(candidate()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].candidateEmail").value("candidate@example.test"));

        mvc.perform(put("/api/recruitment/{id}/interview", id)
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"interviewAt":"2099-12-21T11:00:00","mode":"Hybrid","location":"Bengaluru",
                                 "interviewType":"HR"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interviewMode").value("Hybrid"))
                .andExpect(jsonPath("$.interviewLocation").value("Bengaluru"))
                .andExpect(jsonPath("$.interviewType").value("HR"))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"));

        mvc.perform(put("/api/recruitment/{id}/interview", id)
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"interviewAt":"2099-12-21T11:00:00","mode":"Hybrid","location":"Bengaluru",
                                 "interviewType":"HR"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationStatus").value("NOT_SENT_DUPLICATE"));

        mvc.perform(patch("/api/recruitment/{id}/interview-status", id)
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Completed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interviewStatus").value("Completed"));

        mvc.perform(patch("/api/recruitment/{id}/interview-status", id)
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Cancelled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interviewStatus").value("Cancelled"))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"));

        mvc.perform(patch("/api/recruitment/{id}/interview-status", id)
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Cancelled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationStatus").value("NOT_SENT_DUPLICATE"));

        var allMailCaptor = org.mockito.ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(3)).send(allMailCaptor.capture());
        assertEquals("Interview Rescheduled – Northstar Analytics | TalentSync",
                allMailCaptor.getAllValues().get(1).getSubject());
        assertTrue(allMailCaptor.getAllValues().get(1).getContent().toString().contains("rescheduled"));
        assertEquals("Interview Cancelled – Northstar Analytics | TalentSync",
                allMailCaptor.getAllValues().get(2).getSubject());
        assertTrue(allMailCaptor.getAllValues().get(2).getContent().toString().contains("has been cancelled"));
        for (MimeMessage message : allMailCaptor.getAllValues()) {
            assertEquals("candidate@example.test",
                    ((InternetAddress) message.getAllRecipients()[0]).getAddress());
        }
    }

    @Test
    void emailFailureDoesNotRollBackTheSavedInterview() throws Exception {
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(MimeMessage.class));

        mvc.perform(post("/api/recruitment")
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"applicationId":77,"interviewAt":"2099-12-20T10:30:00",
                                 "mode":"Remote","meetingLink":"https://meet.example.test/session",
                                 "interviewType":"Technical"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"));

        assertEquals(1, repository.count());
        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    void rejectsInterviewsWithoutRemoteMeetingLinks() throws Exception {
        mvc.perform(post("/api/recruitment")
                        .with(recruiter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"applicationId":77,"interviewAt":"2099-12-20T10:30:00","mode":"Remote"}
                                """))
                .andExpect(status().isBadRequest());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor recruiter() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_RECRUITER"))
                .jwt(token -> token.subject("recruiter@example.test")
                        .claim("fullName", "Morgan Recruiter")
                        .claim("roles", java.util.List.of("RECRUITER")));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor candidate() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_CANDIDATE"))
                .jwt(token -> token.subject("candidate@example.test").claim("roles", java.util.List.of("CANDIDATE")));
    }
}
