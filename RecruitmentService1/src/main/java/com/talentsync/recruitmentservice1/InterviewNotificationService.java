package com.talentsync.recruitmentservice1;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class InterviewNotificationService {
    private static final Logger logger = LoggerFactory.getLogger(InterviewNotificationService.class);
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final JavaMailSender mailSender;
    private final String mailHost;
    private final String mailFrom;

    public InterviewNotificationService(
            JavaMailSender mailSender,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:}") String mailFrom) {
        this.mailSender = mailSender;
        this.mailHost = mailHost;
        this.mailFrom = mailFrom;
    }

    public boolean sendScheduled(RecruitmentItem interview) {
        return send(interview, Event.SCHEDULED);
    }

    public boolean sendRescheduled(RecruitmentItem interview) {
        return send(interview, Event.RESCHEDULED);
    }

    public boolean sendCancelled(RecruitmentItem interview) {
        return send(interview, Event.CANCELLED);
    }

    private boolean send(RecruitmentItem interview, Event event) {
        if (!hasText(mailHost) || !hasText(mailFrom)) {
            logger.warn("MAIL_HOST or MAIL_FROM is not configured; {} email skipped for interview {}.",
                    event.name().toLowerCase(Locale.ROOT), interview.id);
            return false;
        }
        if (!hasText(interview.candidateEmail)) {
            logger.warn("Candidate email is missing; {} email skipped for interview {}.",
                    event.name().toLowerCase(Locale.ROOT), interview.id);
            return false;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setTo(interview.candidateEmail);
            helper.setFrom(mailFrom);
            helper.setSubject(event.subject + " – " + valueOr(interview.companyName, "TalentSync") + " | TalentSync");
            helper.setText(renderHtml(interview, event), true);
            mailSender.send(message);
            logger.info("Sent {} email for interview {}.", event.name().toLowerCase(Locale.ROOT), interview.id);
            return true;
        } catch (MessagingException | MailException exception) {
            logger.warn("Could not send {} email for interview {}: {}",
                    event.name().toLowerCase(Locale.ROOT), interview.id, exception.getMessage());
            return false;
        }
    }

    private static String renderHtml(RecruitmentItem interview, Event event) {
        String candidateName = escape(valueOr(interview.candidateName, "Candidate"));
        String jobTitle = valueOr(interview.jobTitle, valueOr(interview.title, "Job " + interview.jobId));
        String companyName = valueOr(interview.companyName, "TalentSync");
        String mode = switch (interview.interviewMode == null ? "" : interview.interviewMode) {
            case "Remote" -> "Online (Remote)";
            case "On-site" -> "Offline (On-site)";
            case "Hybrid" -> "Hybrid";
            default -> valueOr(interview.interviewMode, "Not specified");
        };

        StringBuilder rows = new StringBuilder();
        addRow(rows, "Company Name", companyName);
        addRow(rows, "Job Title", jobTitle);
        addRow(rows, "Interview Date",
                interview.interviewAt == null ? "Not specified" : interview.interviewAt.format(DATE_FORMAT));
        addRow(rows, "Interview Time",
                interview.interviewAt == null ? "Not specified" : interview.interviewAt.format(TIME_FORMAT));
        addRow(rows, "Interview Mode", mode);
        if (hasText(interview.meetingLink) && isHttpUrl(interview.meetingLink)) {
            rows.append("<tr><td style=\"padding:8px 12px;color:#526174\">Meeting Link</td><td style=\"padding:8px 12px\"><a href=\"")
                    .append(escape(interview.meetingLink))
                    .append("\" style=\"color:#1769aa\">Join the online interview</a></td></tr>");
        }
        if (hasText(interview.interviewLocation)) {
            addRow(rows, "Interview Location", interview.interviewLocation);
        }
        addRow(rows, "Interviewer Name", valueOr(interview.interviewerName, interview.recruiterEmail));
        addRow(rows, "Interview Type", valueOr(interview.interviewType, "Other"));
        if (hasText(interview.description)) {
            rows.append("<tr><td style=\"padding:8px 12px;color:#526174;vertical-align:top\">Additional Instructions</td><td style=\"padding:8px 12px\">")
                    .append(escape(interview.description).replace("\r\n", "<br>").replace("\n", "<br>"))
                    .append("</td></tr>");
        }

        String introduction = switch (event) {
            case SCHEDULED -> "Congratulations! An interview has been scheduled for you.";
            case RESCHEDULED -> "Your interview has been rescheduled. Please review the updated details below.";
            case CANCELLED -> "Your interview has been cancelled. The details are included below for reference.";
        };
        String heading = switch (event) {
            case SCHEDULED -> "Interview scheduled";
            case RESCHEDULED -> "Interview rescheduled";
            case CANCELLED -> "Interview cancelled";
        };
        String closing = event == Event.CANCELLED
                ? "If you have questions, please contact the recruitment team."
                : "Please be available at the scheduled time. For online interviews, join using the meeting link provided above.";

        return "<!doctype html><html><body style=\"margin:0;background:#f3f6fa;font-family:Arial,sans-serif;color:#1d2939\">"
                + "<div style=\"max-width:640px;margin:32px auto;padding:32px;background:#ffffff;border:1px solid #e5eaf0;border-radius:12px\">"
                + "<div style=\"font-size:14px;font-weight:700;letter-spacing:1px;color:#1769aa\">TALENTSYNC</div>"
                + "<h1 style=\"margin:18px 0 12px;font-size:24px\">" + heading + "</h1>"
                + "<p>Hello " + candidateName + ",</p><p>" + introduction + "</p>"
                + "<h2 style=\"margin-top:28px;font-size:18px\">Interview Details</h2>"
                + "<table style=\"width:100%;border-collapse:collapse;background:#f8fafc\">" + rows + "</table>"
                + "<p style=\"margin-top:24px\">" + closing + "</p>"
                + "<p>Best wishes,<br>Recruitment Team<br>TalentSync</p></div></body></html>";
    }

    private static void addRow(StringBuilder rows, String label, String value) {
        rows.append("<tr><td style=\"padding:8px 12px;color:#526174\">")
                .append(escape(label))
                .append("</td><td style=\"padding:8px 12px;font-weight:600\">")
                .append(escape(valueOr(value, "Not specified")))
                .append("</td></tr>");
    }

    private static String escape(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value);
    }

    private static String valueOr(String value, String fallback) {
        return hasText(value) ? value.trim() : fallback;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private enum Event {
        SCHEDULED("Interview Scheduled"),
        RESCHEDULED("Interview Rescheduled"),
        CANCELLED("Interview Cancelled");

        private final String subject;

        Event(String subject) {
            this.subject = subject;
        }
    }
}
