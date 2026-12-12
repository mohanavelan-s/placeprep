package com.placeprep.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.model.Notification;
import com.placeprep.model.User;
import com.placeprep.model.UserProfile;
import com.placeprep.repository.UserProfileRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    public record EmailSendResult(
            boolean attempted,
            boolean success,
            String reason,
            String error
    ) {
        public static EmailSendResult sent() {
            return new EmailSendResult(true, true, "sent", null);
        }
        public static EmailSendResult skipped(String reason) {
            return new EmailSendResult(false, false, reason, null);
        }
        public static EmailSendResult failed(String reason, String error) {
            return new EmailSendResult(true, false, reason, error);
        }
    }

    private final UserProfileRepository userProfileRepository;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Value("${placeprep.email.provider:resend}")
    private String emailProvider;

    @Value("${placeprep.email.resend-api-key:}")
    private String resendApiKey;

    @Value("${placeprep.email.resend-from:PlacePrep <notifications@notify.mvdev.in>}")
    private String resendFrom;

    @Value("${placeprep.email.resend-owner-email:${RESEND_OWNER_EMAIL:mohanavelansathiamurthi@gmail.com}}")
    private String resendOwnerEmail;

    private final java.util.concurrent.atomic.AtomicLong unverifiedUntilEpochMs = new java.util.concurrent.atomic.AtomicLong(0);

    @Value("${placeprep.email.allow-smtp-fallback:false}")
    private boolean allowSmtpFallback;

    @Value("${placeprep.email.smtp-host:}")
    private String smtpHost;

    @Value("${placeprep.email.smtp-port:587}")
    private int smtpPort;

    @Value("${placeprep.email.smtp-user:}")
    private String smtpUser;

    @Value("${placeprep.email.smtp-pass:}")
    private String smtpPass;

    @Value("${placeprep.email.smtp-from:}")
    private String smtpFrom;

    @Value("${placeprep.email.smtp-secure:false}")
    private boolean smtpSecure;

    @Value("${placeprep.app.url:https://mvdev.in}")
    private String appUrl;

    public EmailService(
            UserProfileRepository userProfileRepository,
            ObjectMapper objectMapper
    ) {
        this.userProfileRepository = userProfileRepository;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public static String cleanFromAddress(String rawFrom) {
        if (rawFrom == null || rawFrom.isBlank()) {
            return "PlacePrep <notifications@notify.mvdev.in>";
        }
        String s = rawFrom.trim();
        if ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'"))) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.isBlank()) {
            return "PlacePrep <notifications@notify.mvdev.in>";
        }
        if (!s.contains("<") && s.contains("@")) {
            return "PlacePrep <" + s + ">";
        }
        return s;
    }

    public static String extractDomain(String fromAddress) {
        if (fromAddress == null) return "";
        String cleaned = cleanFromAddress(fromAddress);
        int atIndex = cleaned.lastIndexOf('@');
        if (atIndex == -1) return "";
        int end = cleaned.indexOf('>', atIndex);
        if (end == -1) {
            end = cleaned.length();
        }
        return cleaned.substring(atIndex + 1, end).trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmail(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        String trimmed = email.trim();
        return trimmed.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    public boolean isResendConfigured() {
        return resendApiKey != null && !resendApiKey.isBlank();
    }

    public boolean isSmtpConfigured() {
        return smtpHost != null && !smtpHost.isBlank() && smtpUser != null && !smtpUser.isBlank();
    }

    public boolean isEmailConfigured() {
        return isResendConfigured() || isSmtpConfigured();
    }

    public String getPrimaryProvider() {
        if ("smtp".equalsIgnoreCase(emailProvider) && isSmtpConfigured()) {
            return "smtp";
        }
        if (isResendConfigured()) {
            return "resend";
        }
        if (isSmtpConfigured()) {
            return "smtp";
        }
        return null;
    }

    public List<String> getConfiguredProviders() {
        List<String> providers = new ArrayList<>();
        if (isResendConfigured()) providers.add("resend");
        if (isSmtpConfigured()) providers.add("smtp");
        return providers;
    }

    public String getSenderDomain() {
        return extractDomain(cleanFromAddress(resendFrom));
    }

    public String getSenderAddress() {
        return cleanFromAddress(resendFrom);
    }

    private String getSubjectForType(String type) {
        if (type == null) return "PlacePrep notification";
        return switch (type) {
            case "test_notification" -> "PlacePrep notification test";
            case "pending_tasks" -> "PlacePrep: Your tasks for today";
            case "motivation" -> "PlacePrep: Daily preparation briefing";
            case "coach_capsule" -> "PlacePrep: Practice guidance";
            case "daily_inactivity" -> "PlacePrep: Consistency check-in";
            case "missed_streak" -> "PlacePrep: Protect your prep streak";
            case "countdown_urgency" -> "PlacePrep: Milestone reminder";
            default -> "PlacePrep notification";
        };
    }

    public EmailSendResult sendNotificationEmail(User user, Notification notification) {
        if (user == null || !isValidEmail(user.getEmail())) {
            return EmailSendResult.skipped("recipient_missing_email");
        }

        boolean isTest = notification != null && "test_notification".equals(notification.getType());

        // Check user preferences (bypass for test_notification)
        if (!isTest) {
            Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(user.getId());
            if (profileOpt.isPresent()) {
                UserProfile profile = profileOpt.get();
                if (!profile.isNotificationsEnabled()) {
                    return EmailSendResult.skipped("notifications_disabled");
                }
                if (!profile.isNotificationEmailEnabled()) {
                    return EmailSendResult.skipped("email_notifications_disabled");
                }
            }
        }

        if (!isEmailConfigured()) {
            log.info("[email] Dev mode: Notification email for {} skipped (provider not configured). Message: {}",
                    user.getEmail(), notification != null ? notification.getMessage() : "");
            return EmailSendResult.skipped("email_not_configured");
        }

        String subject = getSubjectForType(notification != null ? notification.getType() : null);
        String htmlBody = buildHtmlEmail(user, notification, subject);
        String textBody = buildTextEmail(user, notification, subject);

        // Attempt primary provider
        String provider = getPrimaryProvider();
        if ("resend".equalsIgnoreCase(provider)) {
            EmailSendResult resendResult = sendViaResend(user.getEmail(), subject, htmlBody, textBody, isTest);
            if (resendResult.success()) {
                return resendResult;
            }
            // Fallback to SMTP only if configured and explicitly allowed
            if (isSmtpConfigured() && allowSmtpFallback) {
                log.warn("[email] Resend failed ({}); falling back to SMTP.", resendResult.error());
                return sendViaSmtp(user.getEmail(), subject, htmlBody, textBody);
            }
            return resendResult;
        } else if ("smtp".equalsIgnoreCase(provider)) {
            EmailSendResult smtpResult = sendViaSmtp(user.getEmail(), subject, htmlBody, textBody);
            if (smtpResult.success()) {
                return smtpResult;
            }
            // Fallback to Resend if available
            if (isResendConfigured()) {
                log.warn("[email] SMTP failed ({}); falling back to Resend.", smtpResult.error());
                return sendViaResend(user.getEmail(), subject, htmlBody, textBody, isTest);
            }
            return smtpResult;
        }

        return EmailSendResult.skipped("email_not_configured");
    }

    public boolean isResendDomainVerified() {
        return System.currentTimeMillis() >= unverifiedUntilEpochMs.get();
    }

    private EmailSendResult sendViaResend(String recipientEmail, String subject, String htmlBody, String textBody, boolean isTest) {
        String primaryFrom = cleanFromAddress(resendFrom);
        String domain = extractDomain(primaryFrom);
        boolean isOwner = recipientEmail != null && resendOwnerEmail != null &&
                recipientEmail.trim().equalsIgnoreCase(resendOwnerEmail.trim());

        long now = System.currentTimeMillis();
        boolean cooldownActive = now < unverifiedUntilEpochMs.get();

        // Fast-path: if Resend domain was marked unverified and cooldown is active, skip or fallback for non-test
        if (cooldownActive && !isTest) {
            if (!isOwner) {
                long remainingSeconds = (unverifiedUntilEpochMs.get() - now) / 1000;
                log.info("[email] Resend domain '{}' is unverified. Skipping dispatch to non-owner recipient '{}' (cooldown active for {}s).",
                        domain, recipientEmail, remainingSeconds);
                return EmailSendResult.failed("provider_restricted",
                        "Resend sending domain '" + domain + "' is unverified in Resend. Sandbox mode only permits delivery to verified account owner (" + resendOwnerEmail + "). Complete DNS verification in Resend or set RESEND_FROM to a verified domain.");
            }
            // For verified account owner, use official sandbox onboarding sender directly
            return executeResendRequest("PlacePrep <onboarding@resend.dev>", recipientEmail, subject, htmlBody, textBody, domain);
        }

        // For test notifications or when cooldown expired, execute request with primaryFrom to allow verification
        EmailSendResult result = executeResendRequest(primaryFrom, recipientEmail, subject, htmlBody, textBody, domain);

        if (result.success()) {
            if (unverifiedUntilEpochMs.get() > 0) {
                log.info("[email] Resend domain '{}' is confirmed verified. Cooldown reset.", domain);
            }
            unverifiedUntilEpochMs.set(0);
            return result;
        }

        // If Resend failed due to unverified custom domain (HTTP 403 / domain validation error)
        String errorMsg = result.error() != null ? result.error().toLowerCase() : "";
        boolean isDomainError = "provider_restricted".equals(result.reason()) ||
                errorMsg.contains("403") ||
                errorMsg.contains("verify a domain") ||
                errorMsg.contains("validation_error") ||
                errorMsg.contains("only send testing emails") ||
                errorMsg.contains("sandbox");

        if (isDomainError) {
            unverifiedUntilEpochMs.set(now + 60_000);
            log.warn("[email] Marked Resend domain '{}' unverified (cooldown 60s). Reason: {}", domain, result.error());

            // If recipient is the account owner and this was not an explicit test, retry once with onboarding@resend.dev
            if (!isTest && isOwner && !primaryFrom.contains("onboarding@resend.dev")) {
                log.info("[email] Retrying dispatch to verified account owner '{}' using onboarding@resend.dev", recipientEmail);
                return executeResendRequest("PlacePrep <onboarding@resend.dev>", recipientEmail, subject, htmlBody, textBody, domain);
            }

            return EmailSendResult.failed("provider_restricted",
                    "Resend domain '" + domain + "' is unverified. Sandbox mode only permits delivery to verified account owner (" + resendOwnerEmail + "). Configure DNS records in Resend dashboard or set RESEND_FROM to a verified domain.");
        }

        return result;
    }

    private EmailSendResult executeResendRequest(String from, String recipientEmail, String subject, String htmlBody, String textBody, String domain) {
        try {
            Map<String, Object> payload = Map.of(
                    "from", from,
                    "to", List.of(recipientEmail),
                    "subject", subject,
                    "html", htmlBody,
                    "text", textBody
            );

            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + resendApiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("[email] Successfully sent email via Resend to {} from {}", recipientEmail, from);
                return EmailSendResult.sent();
            } else {
                String body = response.body() != null ? response.body() : "";
                log.error("[email] Resend API error {}: {}", response.statusCode(), body);
                if (response.statusCode() == 403 && (body.contains("only send testing emails") || body.contains("validation_error") || body.contains("verify a domain") || body.contains("domain"))) {
                    return EmailSendResult.failed("provider_restricted", "HTTP 403: Resend domain '" + domain + "' is unverified in Resend. Complete DNS records in Resend dashboard or set RESEND_FROM to a verified domain. Details: " + body);
                }
                return EmailSendResult.failed("resend_delivery_failed", "HTTP " + response.statusCode() + ": " + body);
            }
        } catch (Exception e) {
            log.error("[email] Exception sending email via Resend to {}: {}", recipientEmail, e.getMessage());
            return EmailSendResult.failed("resend_delivery_failed", e.getMessage());
        }
    }

    private EmailSendResult sendViaSmtp(String recipientEmail, String subject, String htmlBody, String textBody) {
        try {
            JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
            mailSender.setHost(smtpHost);
            mailSender.setPort(smtpPort);
            if (smtpUser != null && !smtpUser.isBlank()) {
                mailSender.setUsername(smtpUser);
            }
            if (smtpPass != null && !smtpPass.isBlank()) {
                mailSender.setPassword(smtpPass);
            }

            Properties props = mailSender.getJavaMailProperties();
            props.put("mail.transport.protocol", "smtp");
            props.put("mail.smtp.auth", String.valueOf(smtpUser != null && !smtpUser.isBlank()));
            props.put("mail.smtp.starttls.enable", String.valueOf(!smtpSecure));
            props.put("mail.smtp.ssl.enable", String.valueOf(smtpSecure));
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "10000");

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            String from = (smtpFrom != null && !smtpFrom.isBlank()) ? smtpFrom : (smtpUser != null ? smtpUser : "notifications@placeprep.app");
            helper.setFrom(from);
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(textBody, htmlBody);

            mailSender.send(message);
            log.info("[email] Successfully sent email via SMTP to {}", recipientEmail);
            return EmailSendResult.sent();
        } catch (Exception e) {
            log.error("[email] Exception sending email via SMTP to {}: {}", recipientEmail, e.getMessage());
            String reason = "smtp_delivery_failed";
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("authentication")) {
                reason = "smtp_auth_failed";
            } else if (e.getMessage() != null && e.getMessage().toLowerCase().contains("timeout")) {
                reason = "smtp_connection_timeout";
            }
            return EmailSendResult.failed(reason, e.getMessage());
        }
    }

    public String buildHtmlEmail(User user, Notification notification, String subject) {
        String userName = user.getName() != null && !user.getName().isBlank() ? user.getName() : "Candidate";
        String message = notification != null && notification.getMessage() != null ? notification.getMessage() : "Consistency builds placement success. Show up today to protect your streak.";
        String noteType = notification != null && notification.getType() != null ? notification.getType() : "motivation";
        boolean isTest = "test_notification".equalsIgnoreCase(noteType);
        String actionUrl = appUrl.replaceAll("/$", "") + "/tasks";

        String heading = isTest ? "Your notifications are connected" : "Daily Preparation Briefing";
        String bodyText = isTest
                ? "This is a test notification from PlacePrep. Your account requested this message to verify the notification setup."
                : message;
        String badgeText = isTest ? "NOTIFICATION TEST" : "DAILY BRIEFING";
        String footerNote = isTest
                ? "You received this message because a notification test was initiated from your PlacePrep account."
                : "You received this message because notifications are enabled on your PlacePrep account.";

        String targetRole = user.getTargetRole() != null && !user.getTargetRole().isBlank() ? user.getTargetRole() : "Software Development Engineer";
        int streak = user.getCurrentStreak();
        int solved = user.getSolvedProblems();
        String streakDisplay = streak > 0 ? streak + " days active" : "Starting today";

        String contentBlock;
        if (isTest) {
            contentBlock = """
                <p style="font-size: 15px; line-height: 1.65; color: #E4E4E7; margin: 0 0 20px 0;">
                  %s
                </p>
                <div style="background-color: #16161B; border: 1px solid rgba(255, 255, 255, 0.08); border-radius: 12px; padding: 16px 18px; margin-bottom: 24px;">
                  <div style="font-size: 11px; font-weight: 700; letter-spacing: 0.1em; text-transform: uppercase; color: #A1A1AA; margin-bottom: 8px;">Delivery Status</div>
                  <div style="font-size: 13px; color: #F4F2ED; line-height: 1.5;">
                    &#x2705; Notification channels verified &bull; Remote alerts operational
                  </div>
                </div>
            """.formatted(bodyText);
        } else {
            contentBlock = """
                <p style="font-size: 14px; font-weight: 600; color: #A1A1AA; margin: 0 0 14px 0;">
                  Hi %s,
                </p>
                <div style="background-color: #18181E; border-left: 3px solid #FF2A54; border-radius: 10px; padding: 16px 18px; font-size: 14px; line-height: 1.6; color: #F4F2ED; margin-bottom: 22px; border-top: 1px solid rgba(255, 255, 255, 0.05); border-right: 1px solid rgba(255, 255, 255, 0.05); border-bottom: 1px solid rgba(255, 255, 255, 0.05);">
                  %s
                </div>
                <div style="background-color: #141419; border: 1px solid rgba(255, 255, 255, 0.08); border-radius: 12px; padding: 14px 18px; margin-bottom: 24px;">
                  <table style="width: 100%%; border-collapse: collapse; font-size: 12px;">
                    <tr>
                      <td style="color: #71717A; padding: 4px 0;">Target Track</td>
                      <td style="color: #F4F2ED; font-weight: 600; text-align: right; padding: 4px 0;">%s</td>
                    </tr>
                    <tr>
                      <td style="color: #71717A; padding: 4px 0;">Current Streak</td>
                      <td style="color: #FF2A54; font-weight: 700; text-align: right; padding: 4px 0;">%s</td>
                    </tr>
                    <tr>
                      <td style="color: #71717A; padding: 4px 0;">Solved Problems</td>
                      <td style="color: #F4F2ED; font-weight: 600; text-align: right; padding: 4px 0;">%d</td>
                    </tr>
                  </table>
                </div>
            """.formatted(userName, bodyText, targetRole, streakDisplay, solved);
        }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>%s</title>
              <style>
                body {
                  margin: 0;
                  padding: 0;
                  background-color: #09090B;
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
                  color: #F4F2ED;
                  -webkit-font-smoothing: antialiased;
                }
                .wrapper {
                  width: 100%%;
                  background-color: #09090B;
                  padding: 32px 12px;
                }
                .container {
                  max-width: 580px;
                  margin: 0 auto;
                  background-color: #121215;
                  border: 1px solid rgba(255, 255, 255, 0.08);
                  border-radius: 20px;
                  overflow: hidden;
                  box-shadow: 0 20px 50px rgba(0, 0, 0, 0.7);
                }
                .top-bar {
                  padding: 22px 28px;
                  background: linear-gradient(180deg, #18181D 0%%, #121215 100%%);
                  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
                  display: flex;
                  align-items: center;
                  justify-content: space-between;
                }
                .brand-title {
                  font-size: 18px;
                  font-weight: 800;
                  letter-spacing: 0.14em;
                  color: #F4F2ED;
                  text-transform: uppercase;
                  margin: 0;
                }
                .brand-sub {
                  font-size: 10px;
                  letter-spacing: 0.18em;
                  color: #A1A1AA;
                  text-transform: uppercase;
                  margin-top: 3px;
                }
                .capsule-badge {
                  display: inline-block;
                  padding: 4px 12px;
                  border-radius: 9999px;
                  font-size: 10px;
                  font-weight: 700;
                  letter-spacing: 0.08em;
                  text-transform: uppercase;
                  background-color: rgba(255, 42, 84, 0.12);
                  color: #FF2A54;
                  border: 1px solid rgba(255, 42, 84, 0.3);
                }
                .body-content {
                  padding: 28px;
                }
                .heading {
                  font-size: 22px;
                  font-weight: 700;
                  color: #F4F2ED;
                  letter-spacing: -0.02em;
                  margin: 0 0 16px 0;
                }
                .cta-wrapper {
                  text-align: center;
                  padding: 8px 0 16px 0;
                }
                .cta-btn {
                  display: inline-block;
                  background-color: #FF2A54;
                  color: #FFFFFF !important;
                  font-size: 13px;
                  font-weight: 700;
                  text-decoration: none;
                  padding: 13px 36px;
                  border-radius: 9999px;
                  letter-spacing: 0.04em;
                  box-shadow: 0 4px 20px rgba(255, 42, 84, 0.35);
                }
                .footer {
                  padding: 20px 28px;
                  background-color: #0D0D10;
                  border-top: 1px solid rgba(255, 255, 255, 0.06);
                  text-align: center;
                  font-size: 11px;
                  color: #71717A;
                  line-height: 1.5;
                }
              </style>
            </head>
            <body>
              <div class="wrapper">
                <div class="container">
                  <div class="top-bar">
                    <div>
                      <h1 class="brand-title">PLACEPREP</h1>
                      <div class="brand-sub">Technical Interview Preparation</div>
                    </div>
                    <span class="capsule-badge">%s</span>
                  </div>

                  <div class="body-content">
                    <h2 class="heading">%s</h2>
                    %s
                    <div class="cta-wrapper">
                      <a href="%s" class="cta-btn">Open PlacePrep</a>
                    </div>
                  </div>

                  <div class="footer">
                    %s
                    <div style="margin-top: 8px; color: #52525B;">PlacePrep &bull; Engineering Career Accelerator</div>
                  </div>
                </div>
              </div>
            </body>
            </html>
            """.formatted(
                subject,
                badgeText,
                heading,
                contentBlock,
                actionUrl,
                footerNote
            );
    }

    public String buildTextEmail(User user, Notification notification, String subject) {
        String userName = user.getName() != null && !user.getName().isBlank() ? user.getName() : "Candidate";
        String message = notification != null && notification.getMessage() != null ? notification.getMessage() : "Continuous execution is the prerequisite for technical mastery.";
        String noteType = notification != null && notification.getType() != null ? notification.getType() : "motivation";
        boolean isTest = "test_notification".equalsIgnoreCase(noteType);
        String actionUrl = appUrl.replaceAll("/$", "") + "/tasks";

        String heading = isTest ? "Your notifications are connected" : "Daily Preparation Briefing";
        String bodyText = isTest
                ? "This is a test notification from PlacePrep. Your account requested this message to verify the notification setup."
                : message;
        String footerNote = isTest
                ? "You received this message because a notification test was initiated from your PlacePrep account."
                : "You received this message because notifications are enabled on your PlacePrep account.";

        return """
            ================================================================================
            PLACEPREP | TECHNICAL INTERVIEW PREPARATION
            %s
            ================================================================================

            %s

            Open PlacePrep:
            %s

            --------------------------------------------------------------------------------
            %s
            ================================================================================
            """.formatted(
                heading.toUpperCase(),
                bodyText,
                actionUrl,
                footerNote
            );
    }
}
