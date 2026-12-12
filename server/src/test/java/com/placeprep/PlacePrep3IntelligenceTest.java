package com.placeprep;

import com.placeprep.config.PlacePrepSchemaMigration;
import com.placeprep.controller.ApkController;
import com.placeprep.controller.InviteController;
import com.placeprep.exception.AppException;
import com.placeprep.model.User;
import com.placeprep.repository.CodingSubmissionRepository;
import com.placeprep.repository.ProgressRepository;
import com.placeprep.repository.TaskRepository;
import com.placeprep.repository.UserRepository;
import com.placeprep.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlacePrep3IntelligenceTest {

    @Test
    void schemaMigrationStatementsAreIdempotentAndCoverPlacePrep3Tables() {
        List<String> ddls = PlacePrepSchemaMigration.getDdlStatements();
        String combined = String.join("\n", ddls);
        for (String table : List.of(
                "skill_mastery",
                "skill_evidence_events",
                "job_applications",
                "project_evaluations",
                "interview_sessions",
                "interview_turns",
                "study_commitments",
                "weekly_reflections"
        )) {
            assertTrue(combined.contains("CREATE TABLE IF NOT EXISTS " + table),
                    "Missing idempotent migration for table: " + table);
        }
    }

    @Test
    void intelligenceAndProgressNeverFabricateReadinessOrTopicsWithoutEvidence() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(ResultSetExtractor.class), any())).thenReturn(null);
        when(jdbc.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(), any())).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any())).thenReturn(0);

        IntelligenceService intel = new IntelligenceService(jdbc);
        ProgressRepository progressRepo = mock(ProgressRepository.class);
        when(progressRepo.findLatestByUserId(any())).thenReturn(Optional.empty());
        UserRepository userRepo = mock(UserRepository.class);

        ProgressService progressService = new ProgressService(progressRepo, userRepo, jdbc, intel);

        User u = new User();
        u.setId(UUID.randomUUID());
        u.setReadinessScore(0.0);
        u.setCurrentStreak(0);
        u.setConsistencyScore(0.0);

        Map<String, Object> overview = intel.getIntelligenceOverview(u);
        assertEquals(0.0, ((Number) overview.get("readinessScore")).doubleValue());
        assertEquals("insufficient", overview.get("confidenceLevel"));
        assertTrue(((List<?>) overview.get("weakTopics")).isEmpty());
        assertTrue(((List<?>) overview.get("masteredTopics")).isEmpty());

        Map<String, Object> summary = progressService.getSummary(u);
        assertEquals(0.0, ((Number) summary.get("readinessScore")).doubleValue());
        assertEquals("insufficient", summary.get("confidenceLevel"));
        assertTrue(((List<?>) summary.get("topicStrength")).isEmpty(),
                "Progress summary must not fabricate static DSA/Core/Project strength bars with zero evidence");
        @SuppressWarnings("unchecked")
        Map<String, Object> coachProfile = (Map<String, Object>) summary.get("coachProfile");
        assertTrue(((List<?>) coachProfile.get("weakTopics")).isEmpty());
        assertTrue(((List<?>) coachProfile.get("strongTopics")).isEmpty());
    }

    @Test
    void sm2AndAdaptiveDifficultyProgressAndRecoverCorrectly() {
        double[] rep1 = IntelligenceService.computeSm2(2.5, 1, 0, 5);
        assertEquals(1, (int) rep1[1]);
        assertEquals(1, (int) rep1[2]);

        double[] rep2 = IntelligenceService.computeSm2(rep1[0], (int) rep1[1], (int) rep1[2], 5);
        assertEquals(6, (int) rep2[1]);
        assertEquals(2, (int) rep2[2]);

        assertEquals("medium", IntelligenceService.nextDifficulty("easy", 85.0, 2, 0));
        assertEquals("hard", IntelligenceService.nextDifficulty("medium", 82.0, 3, 0));
        assertEquals("medium", IntelligenceService.nextDifficulty("hard", 35.0, 1, 2));
        assertEquals("easy", IntelligenceService.nextDifficulty("medium", 35.0, 0, 2));
    }

    @Test
    void billingRequiresValidSignatureAndSecret() {
        UserRepository userRepo = mock(UserRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        BillingService unconfigured = new BillingService(userRepo, jdbc, "rzp_test_key", "", "");
        User user = new User();
        user.setId(UUID.randomUUID());

        AppException missingSecretEx = assertThrows(AppException.class, () ->
                unconfigured.verifyPayment(user, Map.of("orderId", "ord_1", "paymentId", "pay_1", "signature", "abc"))
        );
        assertEquals(503, missingSecretEx.getStatus().value());

        BillingService configured = new BillingService(userRepo, jdbc, "rzp_test_key", "super_secret", "hook_secret");
        AppException blankSigEx = assertThrows(AppException.class, () ->
                configured.verifyPayment(user, Map.of("orderId", "ord_1", "paymentId", "pay_1"))
        );
        assertEquals(400, blankSigEx.getStatus().value());

        AppException forgedWebhookEx = assertThrows(AppException.class, () ->
                configured.handleWebhookRaw("{\"event\":\"payment.captured\"}", "forged_signature")
        );
        assertEquals(401, forgedWebhookEx.getStatus().value());
    }

    @Test
    void adminEndpointsEnforceAdminRole() throws NoSuchMethodException {
        Method uploadApk = ApkController.class.getMethod("uploadApk", User.class, org.springframework.web.multipart.MultipartFile.class, String.class);
        PreAuthorize apkAuth = uploadApk.getAnnotation(PreAuthorize.class);
        assertNotNull(apkAuth);
        assertEquals("hasRole('ADMIN')", apkAuth.value());

        Method createInvite = InviteController.class.getMethod("createInvite", User.class, Map.class);
        PreAuthorize inviteAuth = createInvite.getAnnotation(PreAuthorize.class);
        assertNotNull(inviteAuth);
        assertEquals("hasRole('ADMIN')", inviteAuth.value());
    }

    @Test
    void codingEvaluationDoesNotFabricateAcceptedTestsWithoutSandbox() {
        CodingSubmissionRepository subRepo = mock(CodingSubmissionRepository.class);
        TaskRepository taskRepo = mock(TaskRepository.class);
        Judge0Service judge0 = mock(Judge0Service.class);
        when(judge0.executeInSandbox(anyString(), anyString(), anyString(), anyString())).thenReturn(Optional.empty());

        CodingService codingService = new CodingService(subRepo, taskRepo, null, judge0, new LeetCodeCatalogService());
        User user = new User();
        user.setId(UUID.randomUUID());

        Map<String, Object> run = codingService.createRun(user, Map.of(
                "language", "python",
                "sourceCode", "def solve(nums):\n    seen = {}\n    for i, n in enumerate(nums):\n        seen[n] = i\n    return []\n",
                "problemTitle", "Two Sum",
                "expectedOutput", "[0, 1]"
        ));

        assertEquals("analysis_only", run.get("status"));
        assertEquals(false, run.get("isSandboxExecuted"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tests = (List<Map<String, Object>>) run.get("testResults");
        assertFalse(tests.isEmpty());
        assertEquals("not_executed", tests.get(0).get("status"));
        assertNull(tests.get(0).get("passed"));
    }

    @Test
    void companyTracksDistinguishCuratedFromCustomAiGuidance() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        RoleResearchService rrs = new RoleResearchService(null);
        CareerLaunchpadService launchpad = new CareerLaunchpadService(jdbc, rrs, null, null);
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setTargetRole("Backend Engineer");

        Map<String, Object> msft = launchpad.getCompanyTrackDetail(user, "microsoft", "Backend Engineer");
        assertEquals("curated_blueprint", msft.get("provenance"));

        Map<String, Object> unknown = launchpad.getCompanyTrackDetail(user, "google", "Backend Engineer");
        assertEquals("ai_generated_guidance", unknown.get("provenance"));
    }
}
