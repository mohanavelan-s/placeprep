package com.placeprep;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.model.blueprint.CompanyBlueprint;
import com.placeprep.service.AiService;
import com.placeprep.service.AssessmentService;
import com.placeprep.service.CodingService;
import com.placeprep.service.LeetCodeCatalogService;
import com.placeprep.service.ResumeService;
import com.placeprep.service.RoleResearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class AuditFixesVerificationTest {

    private RoleResearchService roleResearchService;
    private LeetCodeCatalogService leetCodeCatalogService;
    private AiService aiService;
    private AssessmentService assessmentService;

    @BeforeEach
    void setUp() {
        roleResearchService = new RoleResearchService(null);
        leetCodeCatalogService = new LeetCodeCatalogService();
        aiService = new AiService(null, null, roleResearchService, leetCodeCatalogService, null, "", "", "test", "test", "", "", "");
        assessmentService = new AssessmentService(null, null, null, leetCodeCatalogService);
    }

    @Test
    @DisplayName("Prep Architect generates genuinely tailored curriculum, resources, and flashcards per role")
    @SuppressWarnings("unchecked")
    void testPrepArchitectRoleTailoringAcrossRoles() {
        CompanyBlueprint generic = roleResearchService.getBlueprintOrDefault("standard_sde");

        RoleResearchService.ResearchReport daReport = roleResearchService.conductResearch(Map.of(
                "companyKey", "custom",
                "customCompanyName", "Zoho",
                "targetRole", "Data Analyst"
        ));
        assertTrue(daReport.diagnosticTopics.stream().anyMatch(t -> t.toLowerCase().contains("sql")),
                "Data Analyst research diagnostic topics must include SQL");

        Map<String, Object> daPlan = aiService.generateDeterministicCurriculum(
                generic, daReport, 90, 2, "Data Analyst",
                List.of("Excel"), List.of("Cohort Analysis", "SQL Joins"), "tamil"
        );
        List<Map<String, Object>> daRoadmap = (List<Map<String, Object>>) daPlan.get("roadmap");
        assertEquals(8, daRoadmap.size());
        assertTrue(daRoadmap.get(0).get("goal").toString().contains("Zoho"));
        assertTrue(daRoadmap.get(0).get("goal").toString().contains("Data Analyst"));
        assertTrue(((List<String>) daRoadmap.get(0).get("focusTopics")).contains("Cohort Analysis"),
                "Student gap topic must be promoted into Week 1 focus");

        List<Map<String, Object>> daTasks = (List<Map<String, Object>>) daPlan.get("tasks");
        List<Map<String, Object>> daDay1Items = (List<Map<String, Object>>) daTasks.get(0).get("items");
        assertEquals(90, daDay1Items.stream().mapToInt(i -> ((Number) i.get("estimatedMinutes")).intValue()).sum());
        assertEquals(175, ((Number) daDay1Items.get(0).get("leetcodeId")).intValue(), "Data Analyst should get SQL problem #175");
        assertTrue(daDay1Items.get(1).get("title").toString().toLowerCase().contains("cohort analysis"),
                "Day 1 Core slot should prioritize student gap topic");

        List<Map<String, Object>> daCards = (List<Map<String, Object>>) daPlan.get("flashcards");
        assertTrue(daCards.stream().anyMatch(c -> c.get("topic").toString().equalsIgnoreCase("SQL")));
        List<Map<String, Object>> daResources = (List<Map<String, Object>>) daPlan.get("resources");
        assertTrue(daResources.stream().anyMatch(r -> r.get("topic").toString().contains("Tamil")));

        // AI Engineer gets distinct flashcards & tasks
        RoleResearchService.ResearchReport aiReport = roleResearchService.conductResearch(Map.of("companyKey", "custom", "customCompanyName", "Zoho", "targetRole", "AI Engineer"));
        Map<String, Object> aiPlan = aiService.generateDeterministicCurriculum(generic, aiReport, 120, 1, "AI Engineer");
        List<Map<String, Object>> aiCards = (List<Map<String, Object>>) aiPlan.get("flashcards");
        assertTrue(aiCards.stream().anyMatch(c -> c.get("topic").toString().equalsIgnoreCase("Transformers") || c.get("topic").toString().equalsIgnoreCase("RAG")));

        // DevOps Engineer gets distinct Kubernetes/SRE content (not lumped into Backend)
        RoleResearchService.ResearchReport opsReport = roleResearchService.conductResearch(Map.of("companyKey", "custom", "customCompanyName", "Acme", "targetRole", "DevOps Engineer"));
        Map<String, Object> opsPlan = aiService.generateDeterministicCurriculum(generic, opsReport, 120, 1, "DevOps Engineer");
        List<Map<String, Object>> opsCards = (List<Map<String, Object>>) opsPlan.get("flashcards");
        assertTrue(opsCards.stream().anyMatch(c -> c.get("topic").toString().equalsIgnoreCase("Kubernetes")));

        // Full Stack Engineer gets distinct full-stack content
        RoleResearchService.ResearchReport fsReport = roleResearchService.conductResearch(Map.of("companyKey", "custom", "customCompanyName", "Acme", "targetRole", "Full Stack Engineer"));
        Map<String, Object> fsPlan = aiService.generateDeterministicCurriculum(generic, fsReport, 120, 1, "Full Stack Engineer");
        List<Map<String, Object>> fsTasks = (List<Map<String, Object>>) fsPlan.get("tasks");
        assertTrue(fsTasks.get(0).get("theme").toString().toLowerCase().contains("react")
                || fsTasks.get(0).get("theme").toString().toLowerCase().contains("full stack"));
    }

    @Test
    @DisplayName("Baseline diagnostics are role-distinct and shuffle safely with seed while preserving correctAnswer text")
    @SuppressWarnings("unchecked")
    void testBaselineRoleBanksAndSeededShuffle() {
        RoleResearchService.ResearchReport da = roleResearchService.conductResearch(Map.of("companyKey", "custom", "targetRole", "Data Analyst"));
        RoleResearchService.ResearchReport ops = roleResearchService.conductResearch(Map.of("companyKey", "custom", "targetRole", "DevOps Engineer"));
        RoleResearchService.ResearchReport sec = roleResearchService.conductResearch(Map.of("companyKey", "custom", "targetRole", "Security Engineer"));
        RoleResearchService.ResearchReport qa = roleResearchService.conductResearch(Map.of("companyKey", "custom", "targetRole", "QA SDET"));
        RoleResearchService.ResearchReport de = roleResearchService.conductResearch(Map.of("companyKey", "custom", "targetRole", "Data Engineer"));

        List<Map<String, Object>> daQ = assessmentService.buildBaselineQuestions(da);
        List<Map<String, Object>> opsQ = assessmentService.buildBaselineQuestions(ops);
        List<Map<String, Object>> secQ = assessmentService.buildBaselineQuestions(sec);
        List<Map<String, Object>> qaQ = assessmentService.buildBaselineQuestions(qa);
        List<Map<String, Object>> deQ = assessmentService.buildBaselineQuestions(de);

        assertEquals(175, daQ.get(4).get("leetcodeNumber"));
        assertEquals(176, deQ.get(4).get("leetcodeNumber"));
        assertEquals(56, opsQ.get(4).get("leetcodeNumber"));
        assertEquals(20, secQ.get(4).get("leetcodeNumber"));
        assertEquals(217, qaQ.get(4).get("leetcodeNumber"));

        assertNotEquals(daQ.get(0).get("prompt"), opsQ.get(0).get("prompt"));
        assertNotEquals(secQ.get(0).get("prompt"), qaQ.get(0).get("prompt"));

        // Seeded shuffle picks from the full role bank and preserves exact correctAnswer text mapping
        Map<String, String> knownDaAnswers = Map.of(
                "Which SQL clause filters grouped aggregate results AFTER GROUP BY executes?", "HAVING",
                "What is the difference between RANK() and DENSE_RANK() when two rows tie for first place?", "RANK() skips 2 and assigns 3 next; DENSE_RANK() assigns 2 next with no gaps",
                "When analyzing heavily right-skewed income or latency data containing extreme outliers, which measure best represents the typical observation?", "Median (50th percentile)",
                "In an A/B test, what does a p-value of 0.03 mean under standard statistical interpretation (alpha = 0.05)?", "Assuming the null hypothesis holds, observing a result at least this extreme has probability 3%",
                "Which join preserves all rows from the left table and fills unmatched right-table columns with NULL?", "LEFT JOIN"
        );

        List<Map<String, Object>> shuffled = assessmentService.buildBaselineQuestions(da, 424242L);
        List<Map<String, Object>> shuffledAgain = assessmentService.buildBaselineQuestions(da, 424242L);
        assertEquals(shuffled, shuffledAgain, "Same session seed must produce identical shuffled output");

        for (int i = 0; i < 4; i++) {
            Map<String, Object> q = shuffled.get(i);
            String prompt = String.valueOf(q.get("prompt"));
            String correctId = String.valueOf(q.get("correctAnswer"));
            List<Map<String, String>> choices = (List<Map<String, String>>) q.get("choices");
            String actualCorrectText = choices.stream()
                    .filter(c -> c.get("id").equals(correctId))
                    .findFirst()
                    .map(c -> c.get("text"))
                    .orElse("");
            assertEquals(knownDaAnswers.get(prompt), actualCorrectText,
                    "Shuffled MCQ correctAnswer letter must still point to the true answer text for: " + prompt);
        }
    }

    @Test
    @DisplayName("ResumeService grounded heuristic rejects empty floor and measures real JD keyword overlap")
    @SuppressWarnings("unchecked")
    void testResumeServiceGroundedScoringAndJdMatch() throws Exception {
        ResumeService service = new ResumeService(null, null, aiService, new ObjectMapper());
        Method m = ResumeService.class.getDeclaredMethod("runHeuristicAnalysis", String.class, String.class, String.class);
        m.setAccessible(true);

        Map<String, Object> weak = (Map<String, Object>) m.invoke(service, "hello world", "AI Engineer", "");
        assertTrue(((Number) weak.get("score")).intValue() <= 15, "Garbage short resume must not receive fake 35 floor");
        assertNull(weak.get("jobMatchScore"));

        String strongAiResume = """
                Summary: Final-year B.Tech AI & Data Science engineer targeting AI Engineer roles.
                Education: B.Tech AI & DS, CGPA 8.9.
                Experience: ML Intern - Built RAG evaluation pipeline reducing hallucinations by 35% and cutting latency by 120ms.
                Projects: Trained PyTorch transformer model with embeddings and vector database deployed via FastAPI and Docker.
                Skills: Python, PyTorch, LLM, RAG, Transformers, Embeddings, Vector, NLP, Evaluation, FastAPI, Docker, SQL, PostgreSQL.
                Achievements: Won national hackathon (500+ teams).
                """;
        String jd = "Seeking AI Engineer skilled in Python, PyTorch, LLM, RAG, Docker, FastAPI, PostgreSQL, and Evaluation metrics.";
        String unrelatedResume = """
                Summary: Event coordinator focused on logistics and campus hospitality.
                Education: BA History.
                Skills: Scheduling, catering, spreadsheets.
                """;

        Map<String, Object> strongRes = (Map<String, Object>) m.invoke(service, strongAiResume, "AI Engineer", jd);
        Map<String, Object> unrelatedRes = (Map<String, Object>) m.invoke(service, unrelatedResume, "AI Engineer", jd);

        int strongJd = ((Number) strongRes.get("jobMatchScore")).intValue();
        int unrelatedJd = ((Number) unrelatedRes.get("jobMatchScore")).intValue();
        assertTrue(strongJd >= 75, "Matching AI resume should score high on JD match, got: " + strongJd);
        assertTrue(unrelatedJd <= 20, "Unrelated resume should score low on JD match, got: " + unrelatedJd);
    }

    @Test
    @DisplayName("CodingService cleanHtmlDescription decodes entities, escaped newlines, and strips stray dashes")
    void testCodingServiceCleanHtmlDescription() throws Exception {
        Method m = CodingService.class.getDeclaredMethod("cleanHtmlDescription", String.class);
        m.setAccessible(true);

        String dirty = "<p>Given nums&#39; length 1 &le; n &le; 10<sup>4</sup>&nbsp;and val &ge; 0.\\n---\\n<li>Keep O(n)</li></p>";
        String cleaned = (String) m.invoke(null, dirty);

        assertFalse(cleaned.contains("&#39;"));
        assertFalse(cleaned.contains("&le;"));
        assertFalse(cleaned.contains("&ge;"));
        assertFalse(cleaned.contains("&nbsp;"));
        assertFalse(cleaned.contains("<sup>"));
        assertFalse(cleaned.contains("\\n"));
        assertFalse(cleaned.contains("---"));
        assertTrue(cleaned.contains("'"));
        assertTrue(cleaned.contains("<="));
        assertTrue(cleaned.contains(">="));
        assertTrue(cleaned.contains("10^4"));
        assertTrue(cleaned.contains("• Keep O(n)"));
    }

    @Test
    @DisplayName("Dynamic assessments tailor MCQ, fill_blank, ordering, and coding per role with safe choice shuffling")
    @SuppressWarnings("unchecked")
    void testDynamicAssessmentsTailoredAcrossAllTypes() {
        List<Map<String, Object>> daMcq = assessmentService.buildQuestionsForType("mcq", List.of(), Map.of(), "Data Analyst", 101L);
        List<Map<String, Object>> aiMcq = assessmentService.buildQuestionsForType("mcq", List.of(), Map.of(), "AI Engineer", 101L);
        List<Map<String, Object>> feMcq = assessmentService.buildQuestionsForType("mcq", List.of(), Map.of(), "Frontend Engineer", 101L);

        assertEquals(4, daMcq.size());
        assertEquals(4, aiMcq.size());
        assertEquals(4, feMcq.size());
        assertNotEquals(daMcq.get(0).get("prompt"), aiMcq.get(0).get("prompt"));
        assertNotEquals(aiMcq.get(0).get("prompt"), feMcq.get(0).get("prompt"));

        // Different seeds randomize question order / selection
        List<Map<String, Object>> daMcqSeed2 = assessmentService.buildQuestionsForType("mcq", List.of(), Map.of(), "Data Analyst", 99999L);
        List<String> prompts1 = daMcq.stream().map(q -> String.valueOf(q.get("prompt"))).toList();
        List<String> prompts2 = daMcqSeed2.stream().map(q -> String.valueOf(q.get("prompt"))).toList();
        assertNotEquals(prompts1, prompts2, "Different seeds should randomize selected/ordered questions");

        // All 3 other assessment types also tailor to target role
        List<Map<String, Object>> daFill = assessmentService.buildQuestionsForType("fill_blank", List.of(), Map.of(), "Data Analyst", 7L);
        List<Map<String, Object>> aiOrd = assessmentService.buildQuestionsForType("ordering", List.of(), Map.of(), "AI Engineer", 7L);
        List<Map<String, Object>> daCode = assessmentService.buildQuestionsForType("coding", List.of(), Map.of(), "Data Analyst", 7L);
        assertTrue(daFill.stream().anyMatch(q -> q.get("topic").toString().toLowerCase().contains("sql") || q.get("topic").toString().toLowerCase().contains("stat")));
        assertTrue(aiOrd.stream().anyMatch(q -> q.get("topic").toString().toLowerCase().contains("ml") || q.get("topic").toString().toLowerCase().contains("rag") || q.get("topic").toString().toLowerCase().contains("transformer")));
        assertTrue(daCode.stream().allMatch(q -> q.get("topic").toString().toLowerCase().contains("sql")));
    }

    @Test
    @DisplayName("Roadmap weeks carry current startDate/endDate starting today (never past dates)")
    @SuppressWarnings("unchecked")
    void testRoadmapDatedFromToday() {
        CompanyBlueprint generic = roleResearchService.getBlueprintOrDefault("standard_sde");
        RoleResearchService.ResearchReport report = roleResearchService.conductResearch(Map.of("companyKey", "custom", "targetRole", "AI Engineer"));
        Map<String, Object> plan = aiService.generateDeterministicCurriculum(generic, report, 90, 2, "AI Engineer");
        List<Map<String, Object>> roadmap = (List<Map<String, Object>>) plan.get("roadmap");
        String todayStr = java.time.LocalDate.now().toString();
        assertEquals(todayStr, roadmap.get(0).get("startDate"), "Week 1 must start today, never in the past");
        assertNotNull(roadmap.get(0).get("endDate"));
        assertEquals("ai_engineer", roadmap.get(0).get("roleTrack"));
    }
}
