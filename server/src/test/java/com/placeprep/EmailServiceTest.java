package com.placeprep;

import com.placeprep.model.Notification;
import com.placeprep.model.User;
import com.placeprep.model.UserProfile;
import com.placeprep.repository.UserProfileRepository;
import com.placeprep.repository.UserRepository;
import com.placeprep.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class EmailServiceTest {

    @Autowired
    private EmailService emailService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    private User testUser;

    @BeforeEach
    void setup() {
        testUser = userRepository.findByEmail("email_service_test_user@placeprep.test").orElseGet(() -> {
            User u = new User();
            u.setName("Email Candidate");
            u.setUsername("email_candidate");
            u.setEmail("email_service_test_user@placeprep.test");
            u.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz1234567890");
            u.setRole("user");
            return userRepository.createUser(u);
        });
    }

    @Test
    void testCleanFromAddress() {
        // Double quotes stripped
        assertEquals("PlacePrep <notifications@notify.mvdev.in>",
                EmailService.cleanFromAddress("\"PlacePrep <notifications@notify.mvdev.in>\""));

        // Single quotes stripped
        assertEquals("PlacePrep <notifications@notify.mvdev.in>",
                EmailService.cleanFromAddress("'PlacePrep <notifications@notify.mvdev.in>'"));

        // Bare email formatted with PlacePrep display name
        assertEquals("PlacePrep <notifications@notify.mvdev.in>",
                EmailService.cleanFromAddress("notifications@notify.mvdev.in"));

        // Null and blank fallbacks
        assertEquals("PlacePrep <notifications@notify.mvdev.in>",
                EmailService.cleanFromAddress(null));
        assertEquals("PlacePrep <notifications@notify.mvdev.in>",
                EmailService.cleanFromAddress("   "));
        assertEquals("PlacePrep <notifications@notify.mvdev.in>",
                EmailService.cleanFromAddress("\"\""));
    }

    @Test
    void testExtractDomain() {
        assertEquals("notify.mvdev.in",
                EmailService.extractDomain("PlacePrep <notifications@notify.mvdev.in>"));
        assertEquals("notify.mvdev.in",
                EmailService.extractDomain("\"PlacePrep <notifications@notify.mvdev.in>\""));
        assertEquals("resend.dev",
                EmailService.extractDomain("PlacePrep <onboarding@resend.dev>"));
        assertEquals("mvdev.in",
                EmailService.extractDomain("support@mvdev.in"));
        assertEquals("",
                EmailService.extractDomain("invalid-string"));
        assertEquals("",
                EmailService.extractDomain(null));
    }

    @Test
    void testIsValidEmail() {
        assertTrue(EmailService.isValidEmail("user@example.com"));
        assertTrue(EmailService.isValidEmail("mohanavelansathiamurthi@gmail.com"));
        assertTrue(EmailService.isValidEmail("candidate+prep@notify.mvdev.in"));

        assertFalse(EmailService.isValidEmail(null));
        assertFalse(EmailService.isValidEmail(""));
        assertFalse(EmailService.isValidEmail("not-an-email"));
        assertFalse(EmailService.isValidEmail("@missing-local.com"));
        assertFalse(EmailService.isValidEmail("user@missing-tld"));
    }

    @Test
    void testTestNotificationBypassesDisabledPreferences() {
        UserProfile profile = userProfileRepository.findByUserId(testUser.getId()).orElseGet(() -> {
            UserProfile p = new UserProfile();
            p.setUserId(testUser.getId());
            return p;
        });
        profile.setNotificationsEnabled(false);
        profile.setNotificationEmailEnabled(false);
        userProfileRepository.upsertProfile(profile);

        // Routine notification should be skipped due to preferences
        Notification routine = new Notification();
        routine.setUserId(testUser.getId());
        routine.setType("pending_tasks");
        routine.setMessage("Routine tasks alert");
        routine.setDeliveryChannels(List.of("email"));

        EmailService.EmailSendResult routineResult = emailService.sendNotificationEmail(testUser, routine);
        assertTrue(!routineResult.attempted() || "notifications_disabled".equals(routineResult.reason())
                || "email_notifications_disabled".equals(routineResult.reason()));

        // Test notification must bypass preference checks
        Notification testNote = new Notification();
        testNote.setUserId(testUser.getId());
        testNote.setType("test_notification");
        testNote.setMessage("Test signal");
        testNote.setDeliveryChannels(List.of("email"));

        EmailService.EmailSendResult testResult = emailService.sendNotificationEmail(testUser, testNote);
        // It shouldn't be skipped for disabled preferences
        assertNotEquals("notifications_disabled", testResult.reason());
        assertNotEquals("email_notifications_disabled", testResult.reason());
    }

    @Test
    void testTestNotificationEmailRendering() throws Exception {
        Notification testNote = new Notification();
        testNote.setUserId(testUser.getId());
        testNote.setType("test_notification");
        testNote.setMessage("Test notification message");

        String html = emailService.buildHtmlEmail(testUser, testNote, "PlacePrep notification test");
        assertNotNull(html);
        assertTrue(html.contains("PLACEPREP"));
        assertTrue(html.contains("Your notifications are connected"));
        assertTrue(html.contains("This is a test notification from PlacePrep"));
        assertTrue(html.contains("Open PlacePrep"));
        assertTrue(html.contains("You received this message because a notification test was initiated from your PlacePrep account"));
        assertFalse(html.contains("Commander"), "Must not contain military Commander label");

        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target"));
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/test_email_rendered.html"), html);
    }

    @Test
    void testMotivationalEmailRendering() throws Exception {
        Notification note = new Notification();
        note.setUserId(testUser.getId());
        note.setType("motivation");
        note.setMessage("Keep up your momentum today! Consistency builds placement success.");

        String html = emailService.buildHtmlEmail(testUser, note, "PlacePrep: Daily preparation briefing");
        assertNotNull(html);
        assertTrue(html.contains("PLACEPREP"));
        assertTrue(html.contains("Daily Preparation Briefing"));
        assertTrue(html.contains("Hi Email Candidate"));
        assertTrue(html.contains("Open PlacePrep"));
        assertFalse(html.contains("Commander"), "Must not contain military Commander label");

        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target"));
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/motivational_email_rendered.html"), html);
    }
}
