package com.placeprep;

import com.placeprep.model.Resume;
import com.placeprep.model.User;
import com.placeprep.repository.ResumeRepository;
import com.placeprep.repository.UserRepository;
import com.placeprep.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class ResumeFileDownloadTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResumeRepository resumeRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User userA;
    private User userB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setup() {
        userA = userRepository.findByEmail("resume_download_user_a@placeprep.test").orElseGet(() -> {
            User u = new User();
            u.setName("Resume Tester A");
            u.setUsername("resume_tester_a");
            u.setEmail("resume_download_user_a@placeprep.test");
            u.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz1234567890");
            u.setRole("user");
            return userRepository.createUser(u);
        });

        userB = userRepository.findByEmail("resume_download_user_b@placeprep.test").orElseGet(() -> {
            User u = new User();
            u.setName("Resume Tester B");
            u.setUsername("resume_tester_b");
            u.setEmail("resume_download_user_b@placeprep.test");
            u.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz1234567890");
            u.setRole("user");
            return userRepository.createUser(u);
        });

        tokenA = jwtTokenProvider.generateToken(userA);
        tokenB = jwtTokenProvider.generateToken(userB);
    }

    @Test
    void testDownloadResumeWithExtractedTextFallback() throws Exception {
        Resume resume = new Resume();
        resume.setUserId(userA.getId());
        resume.setFileName("software_engineer_resume.pdf");
        resume.setMimeType("application/pdf");
        resume.setSizeBytes(1024);
        resume.setScore(85);
        resume.setExtractedText("John Doe - Senior Software Engineer\nExperience in Java, Spring Boot, React.");
        resume.setStrengths(List.of("Java", "Spring Boot"));
        resume.setImprovements(List.of("Add metrics"));
        resume.setKeywords(List.of("Java", "Backend"));
        resume.setSections(Map.of("skills", true, "experience", true));
        resume.setStorageProvider("local");
        resume.setCreatedAt(OffsetDateTime.now());

        Resume saved = resumeRepository.createResume(resume);

        // 1. Authenticated via Authorization Bearer header
        mockMvc.perform(get("/api/resume/" + saved.getId() + "/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("software_engineer_resume")))
                .andExpect(content().string(containsString("Senior Software Engineer")));

        // 2. Authenticated via query parameter ?token=...
        mockMvc.perform(get("/api/resume/" + saved.getId() + "/file")
                        .param("token", tokenA))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(content().string(containsString("Senior Software Engineer")));

        // 3. User B cannot access User A's resume (must return 404)
        mockMvc.perform(get("/api/resume/" + saved.getId() + "/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 4. Latest resume endpoint works for User A
        mockMvc.perform(get("/api/resume/latest/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")));
    }

    @Test
    void testDocxResumeDownloadSetsAttachmentDisposition() throws Exception {
        Resume resume = new Resume();
        resume.setUserId(userA.getId());
        resume.setFileName("candidate_cv.docx");
        resume.setMimeType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        resume.setSizeBytes(2048);
        resume.setScore(90);
        resume.setExtractedText("Candidate CV Content\nFull Stack Developer");
        resume.setStrengths(List.of("Full Stack"));
        resume.setImprovements(List.of());
        resume.setKeywords(List.of("React", "Node"));
        resume.setSections(Map.of("skills", true));
        resume.setStorageProvider("cloudinary");
        resume.setCreatedAt(OffsetDateTime.now());

        Resume saved = resumeRepository.createResume(resume);

        mockMvc.perform(get("/api/resume/" + saved.getId() + "/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("candidate_cv")));
    }
}
