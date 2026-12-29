package com.placeprep.service;

import com.placeprep.exception.AppException;
import com.placeprep.model.AssessmentSession;
import com.placeprep.model.User;
import com.placeprep.model.blueprint.CompanyBlueprint;
import com.placeprep.repository.AssessmentRepository;
import com.placeprep.service.RoleResearchService.ResearchReport;
import com.placeprep.util.JsonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class AssessmentService {

    private final AssessmentRepository assessmentRepository;
    private final AiService aiService;
    private final JdbcTemplate jdbcTemplate;
    private final LeetCodeCatalogService leetCodeCatalogService;
    private final IntelligenceService intelligenceService;

    @Autowired
    public AssessmentService(
            AssessmentRepository assessmentRepository,
            @Lazy AiService aiService,
            JdbcTemplate jdbcTemplate,
            @Autowired(required = false) LeetCodeCatalogService leetCodeCatalogService,
            @Autowired(required = false) @Lazy IntelligenceService intelligenceService
    ) {
        this.assessmentRepository = assessmentRepository;
        this.aiService = aiService;
        this.jdbcTemplate = jdbcTemplate;
        this.leetCodeCatalogService = leetCodeCatalogService != null ? leetCodeCatalogService : new LeetCodeCatalogService();
        this.intelligenceService = intelligenceService;
    }

    public AssessmentService(
            AssessmentRepository assessmentRepository,
            @Lazy AiService aiService,
            JdbcTemplate jdbcTemplate,
            @Autowired(required = false) LeetCodeCatalogService leetCodeCatalogService
    ) {
        this(assessmentRepository, aiService, jdbcTemplate, leetCodeCatalogService, null);
    }

    public AssessmentService(
            AssessmentRepository assessmentRepository,
            AiService aiService,
            JdbcTemplate jdbcTemplate
    ) {
        this(assessmentRepository, aiService, jdbcTemplate, new LeetCodeCatalogService());
    }

    public Map<String, Object> getOverview(User user) {
        List<AssessmentSession> sessions = assessmentRepository.listByUser(user.getId(), 20);

        long completed = sessions.stream().filter(s -> "completed".equalsIgnoreCase(s.getStatus())).count();
        double avgScore = sessions.stream()
                .filter(s -> "completed".equalsIgnoreCase(s.getStatus()) && s.getScore() != null)
                .mapToDouble(AssessmentSession::getScore)
                .average()
                .orElse(0.0);

        Set<String> weakSpots = new LinkedHashSet<>();
        sessions.forEach(s -> {
            if (s.getWeakSpots() != null) {
                weakSpots.addAll(s.getWeakSpots());
            }
        });

        // Resolve active plan summary so Assessments page never falsely reports missing plan
        Map<String, Object> latestPlan = aiService.getLatestPrepPlan(user);
        Map<String, Object> activePlanSummary = null;
        if (latestPlan != null) {
            activePlanSummary = new LinkedHashMap<>();
            activePlanSummary.put("id", latestPlan.get("id"));
            activePlanSummary.put("title", latestPlan.getOrDefault("title", "Placement Preparation Track"));
            activePlanSummary.put("targetRole", latestPlan.getOrDefault("targetRole", "SDE Intern"));
            activePlanSummary.put("targetTopics", latestPlan.getOrDefault("targetTopics", List.of()));
            activePlanSummary.put("knownTopics", latestPlan.getOrDefault("knownTopics", List.of()));
            activePlanSummary.put("timePerDay", latestPlan.getOrDefault("timePerDay", 120));
            activePlanSummary.put("durationMonths", latestPlan.getOrDefault("durationMonths", 1));
            activePlanSummary.put("version", latestPlan.getOrDefault("version", 1));
            activePlanSummary.put("isActive", latestPlan.getOrDefault("isActive", true));
        }

        // Most recent in-progress or draft session
        AssessmentSession currentSession = sessions.stream()
                .filter(s -> !"completed".equalsIgnoreCase(s.getStatus()))
                .findFirst()
                .orElse(sessions.isEmpty() ? null : sessions.get(0));

        Map<String, Object> pendingBaseline = getPendingBaseline(user);

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("activePlan", activePlanSummary);
        overview.put("pendingBaseline", pendingBaseline);
        overview.put("currentSession", currentSession);
        overview.put("recentSessions", sessions);
        overview.put("recentAssessments", sessions);
        overview.put("totalAssessments", sessions.size());
        overview.put("completedCount", completed);
        overview.put("averageScore", Math.round(avgScore * 100.0) / 100.0);
        overview.put("identifiedWeakSpots", new ArrayList<>(weakSpots));

        return overview;
    }

    public Map<String, Object> getPendingBaseline(User user) {
        // 1. Check existing sessions for an uncompleted baseline
        List<AssessmentSession> sessions = assessmentRepository.listByUser(user.getId(), 20);
        for (AssessmentSession s : sessions) {
            Map<String, Object> meta = s.getMetadata();
            if (meta != null && (Boolean.TRUE.equals(meta.get("isBaseline")) || "baseline".equalsIgnoreCase(String.valueOf(meta.get("assessmentScope"))))) {
                if (!"completed".equalsIgnoreCase(s.getStatus())) {
                    Map<String, Object> res = new LinkedHashMap<>();
                    res.put("hasPending", true);
                    res.put("session", s);
                    res.put("id", s.getId().toString());
                    res.put("planId", s.getPlanId() != null ? s.getPlanId().toString() : null);
                    res.put("status", s.getStatus());
                    res.put("durationMinutes", s.getDurationMinutes());
                    res.put("targetRole", meta.getOrDefault("targetRole", "SDE"));
                    res.put("companyName", meta.getOrDefault("companyName", "Target Company"));
                    res.put("seniority", meta.getOrDefault("seniority", "Mid-Level"));
                    res.put("diagnosticTopics", meta.get("diagnosticTopics"));
                    res.put("isGeneralGuidance", meta.getOrDefault("isGeneralGuidance", false));
                    res.put("guidanceClassification", meta.get("guidanceClassification"));
                    res.put("sections", meta.get("sections"));
                    res.put("startedAt", s.getStartedAt() != null ? s.getStartedAt().toString() : null);
                    return res;
                }
            }
        }

        // 2. Check active plan if status is assessment_pending
        try {
            List<Map<String, Object>> plans = jdbcTemplate.query(
                    "SELECT id, target_role, metadata FROM prep_plans WHERE user_id = ? AND is_active = TRUE ORDER BY created_at DESC LIMIT 1",
                    (rs, rowNum) -> {
                        Map<String, Object> m = JsonUtil.toMap(rs.getString("metadata"));
                        return Map.of("id", rs.getObject("id"), "role", rs.getString("target_role"), "meta", m);
                    },
                    user.getId()
            );
            if (!plans.isEmpty()) {
                Map<String, Object> p = plans.get(0);
                Map<String, Object> meta = (Map<String, Object>) p.get("meta");
                String status = (String) meta.get("status");
                String pendingId = (String) meta.get("pendingBaselineAssessmentId");
                if ("assessment_pending".equalsIgnoreCase(status) && pendingId != null) {
                    try {
                        Optional<AssessmentSession> opt = assessmentRepository.findById(UUID.fromString(pendingId), user.getId());
                        if (opt.isPresent() && !"completed".equalsIgnoreCase(opt.get().getStatus())) {
                            AssessmentSession s = opt.get();
                            Map<String, Object> res = new LinkedHashMap<>();
                            res.put("hasPending", true);
                            res.put("session", s);
                            res.put("id", s.getId().toString());
                            res.put("planId", p.get("id").toString());
                            res.put("status", s.getStatus());
                            res.put("durationMinutes", s.getDurationMinutes());
                            res.put("targetRole", p.get("role"));
                            res.put("companyName", meta.getOrDefault("companyName", "Target Company"));
                            res.put("seniority", meta.getOrDefault("seniority", "Mid-Level"));
                            res.put("diagnosticTopics", meta.get("diagnosticTopics"));
                            res.put("isGeneralGuidance", meta.getOrDefault("isGeneralGuidance", false));
                            res.put("guidanceClassification", meta.get("guidanceClassification"));
                            res.put("sections", s.getMetadata() != null ? s.getMetadata().get("sections") : null);
                            res.put("startedAt", s.getStartedAt() != null ? s.getStartedAt().toString() : null);
                            return res;
                        }
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}

        Map<String, Object> empty = new LinkedHashMap<>();
        empty.put("hasPending", false);
        return empty;
    }

    public AssessmentSession activateAssessment(User user, UUID assessmentId) {
        AssessmentSession session = assessmentRepository.findById(assessmentId, user.getId())
                .orElseThrow(() -> new AppException("Assessment session not found.", HttpStatus.NOT_FOUND));

        if (session.getStartedAt() == null || !"started".equalsIgnoreCase(session.getStatus())) {
            session.setStatus("started");
            session.setStartedAt(OffsetDateTime.now());
            session = assessmentRepository.updateSession(assessmentId, user.getId(), session)
                    .orElse(session);
        }
        return session;
    }

    public Map<String, Object> generateAssessment(User user, Map<String, Object> payload) {
        String type = (String) payload.getOrDefault("assessmentType", "mcq");
        String scope = (String) payload.getOrDefault("assessmentScope", "daily");
        Integer duration = payload.containsKey("durationMinutes") ? ((Number) payload.get("durationMinutes")).intValue() : 20;

        Map<String, Object> activePlan = aiService.getLatestPrepPlan(user);
        if (activePlan == null) {
            try {
                activePlan = aiService.createAndPersistPlan(user, Map.of(
                        "targetRole", user.getTargetRole() != null ? user.getTargetRole() : "Software Development Engineer",
                        "companyKey", "google",
                        "durationMonths", 3,
                        "timePerDay", 120
                ));
            } catch (Exception e) {
                activePlan = Map.of(
                        "id", UUID.randomUUID().toString(),
                        "title", "Core Software Engineering Track",
                        "targetRole", user.getTargetRole() != null ? user.getTargetRole() : "SDE",
                        "targetTopics", List.of("Arrays", "Binary Search", "Trees", "SQL", "Dynamic Programming"),
                        "knownTopics", List.of("Basics"),
                        "timePerDay", 120,
                        "durationMonths", 3
                );
            }
        }

        UUID planId = null;
        if (activePlan.containsKey("id") && activePlan.get("id") != null) {
            try {
                planId = UUID.fromString(String.valueOf(activePlan.get("id")));
            } catch (Exception ignored) {}
        }

        List<String> targetTopics = (activePlan.get("targetTopics") instanceof List<?> list)
                ? list.stream().map(String::valueOf).toList()
                : List.of("Arrays", "Binary Search", "Trees", "SQL", "Dynamic Programming");

        String requestedRole = payload.get("targetRole") instanceof String s && !s.isBlank() ? s.trim() : null;
        String effectiveRole = requestedRole != null
                ? requestedRole
                : (activePlan.get("targetRole") instanceof String pr && !pr.isBlank()
                        ? pr.trim()
                        : (user.getTargetRole() != null && !user.getTargetRole().isBlank() ? user.getTargetRole().trim() : "Software Development Engineer"));

        long sessionSeed = System.nanoTime() ^ Objects.hash(user.getId(), effectiveRole.toLowerCase(Locale.ROOT), type, scope);
        List<Map<String, Object>> questions = buildQuestionsForType(type, targetTopics, activePlan, effectiveRole, sessionSeed);

        AssessmentSession session = new AssessmentSession();
        session.setUserId(user.getId());
        session.setPlanId(planId);
        session.setAssessmentType(type);
        session.setDurationMinutes(duration);
        session.setStatus("started");
        session.setQuestions(questions);
        session.setStartedAt(OffsetDateTime.now());

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("scope", scope);
        metadata.put("targetRole", effectiveRole);
        metadata.put("companyName", activePlan.get("companyName"));
        metadata.put("version", activePlan.get("version"));
        metadata.put("randomized", true);
        session.setMetadata(metadata);

        AssessmentSession created = assessmentRepository.createSession(session);

        Map<String, Object> planSummary = new LinkedHashMap<>();
        planSummary.put("id", activePlan.get("id"));
        planSummary.put("title", activePlan.getOrDefault("title", "Placement Preparation Track"));
        planSummary.put("targetRole", activePlan.getOrDefault("targetRole", "SDE Intern"));
        planSummary.put("targetTopics", activePlan.getOrDefault("targetTopics", List.of()));
        planSummary.put("knownTopics", activePlan.getOrDefault("knownTopics", List.of()));
        planSummary.put("timePerDay", activePlan.getOrDefault("timePerDay", 120));
        planSummary.put("durationMonths", activePlan.getOrDefault("durationMonths", 1));
        planSummary.put("version", activePlan.getOrDefault("version", 1));
        planSummary.put("isActive", activePlan.getOrDefault("isActive", true));

        return Map.of("session", created, "activePlan", planSummary);
    }

    @SuppressWarnings("unchecked")
    public AssessmentSession submitAssessment(User user, UUID assessmentId, Map<String, Object> payload) {
        AssessmentSession session = assessmentRepository.findById(assessmentId, user.getId())
                .orElseThrow(() -> new AppException("Assessment session not found.", HttpStatus.NOT_FOUND));

        Map<String, Object> answers = (Map<String, Object>) payload.getOrDefault("answers", Map.of());
        Map<String, Object> answerStats = (Map<String, Object>) payload.getOrDefault("answerStats", Map.of());
        List<Map<String, Object>> questions = session.getQuestions() != null ? session.getQuestions() : List.of();

        int correctCount = 0;
        List<String> detectedWeakSpots = new ArrayList<>();
        List<Map<String, Object>> questionResults = new ArrayList<>();

        for (int i = 0; i < questions.size(); i++) {
            Map<String, Object> q = questions.get(i);
            String qId = String.valueOf(q.getOrDefault("id", "q" + (i + 1)));
            String topic = String.valueOf(q.getOrDefault("topic", "General Problem Solving"));
            String qType = String.valueOf(q.getOrDefault("type", session.getAssessmentType()));
            Object correctAnsObj = q.get("correctAnswer");
            Object userAnsObj = answers.get(qId);
            String userAnsStr = userAnsObj != null ? String.valueOf(userAnsObj).trim() : "";

            boolean isCorrect = false;
            String feedback = "";

            if ("ordering".equalsIgnoreCase(qType)) {
                List<?> expectedOrder = (List<?>) q.get("correctOrder");
                if (expectedOrder != null && !userAnsStr.isBlank()) {
                    try {
                        List<?> parsedOrder = JsonUtil.toList(userAnsStr, String.class);
                        isCorrect = expectedOrder.equals(parsedOrder);
                    } catch (Exception ignored) {
                        isCorrect = false;
                    }
                }
                feedback = isCorrect
                        ? "Flawless reasoning sequence. Steps arranged in standard optimal execution order."
                        : "Suboptimal reasoning order. Review preconditions and boundary validation steps first.";
            } else if ("coding".equalsIgnoreCase(qType)) {
                // Deterministic structural check: require substantive non-comment code/explanation rather than placeholder text
                String stripped = userAnsStr.replaceAll("(?m)^\\s*(//|#|--).*$", "").trim();
                isCorrect = stripped.length() >= 15
                        && !stripped.equalsIgnoreCase("pass")
                        && !stripped.toLowerCase().contains("not started")
                        && !stripped.toLowerCase().contains("todo");
                feedback = isCorrect
                        ? "Substantive coding response recorded. Run full test-case verification in Coding Lab for runtime execution marks."
                        : "Coding exercise was skipped, too brief, or contains only placeholder text.";
            } else if ("fill_blank".equalsIgnoreCase(qType)) {
                if (correctAnsObj != null && !userAnsStr.isBlank()) {
                    String expected = cleanAnswerString(String.valueOf(correctAnsObj));
                    String actual = cleanAnswerString(userAnsStr);
                    isCorrect = !expected.isEmpty() && actual.equalsIgnoreCase(expected);
                    if (!isCorrect && q.get("acceptedAnswers") instanceof List<?> accepted) {
                        for (Object alt : accepted) {
                            if (alt != null && actual.equalsIgnoreCase(cleanAnswerString(String.valueOf(alt)))) {
                                isCorrect = true;
                                break;
                            }
                        }
                    }
                }
                feedback = isCorrect
                        ? "Precise recall of the core algorithmic invariant."
                        : "Incorrect or incomplete recall. Expected: " + correctAnsObj + ". Review standard invariant definitions.";
            } else {
                // Default MCQ
                if (correctAnsObj != null && !userAnsStr.isBlank()) {
                    String ca = correctAnsObj.toString().trim();
                    isCorrect = ca.equalsIgnoreCase(userAnsStr)
                            || userAnsStr.toLowerCase().startsWith(ca.toLowerCase() + ".")
                            || userAnsStr.toLowerCase().startsWith(ca.toLowerCase() + ":")
                            || userAnsStr.toLowerCase().startsWith(ca.toLowerCase() + " ");
                }
                feedback = isCorrect
                        ? "Accurate selection demonstrating solid concept understanding."
                        : "Incorrect choice. Review core complexity and structural properties for " + topic + ".";
            }

            if (isCorrect) {
                correctCount++;
            } else {
                if (!detectedWeakSpots.contains(topic)) {
                    detectedWeakSpots.add(topic);
                }
            }

            Map<String, Object> qResult = new LinkedHashMap<>();
            qResult.put("questionId", qId);
            qResult.put("topic", topic);
            qResult.put("score", isCorrect ? 1.0 : 0.0);
            qResult.put("correct", isCorrect);
            qResult.put("feedback", feedback);
            questionResults.add(qResult);

            if (intelligenceService != null) {
                int timeSec = 60;
                if (answerStats.get(qId) instanceof Map<?, ?> qStat && qStat.get("timeSpentSeconds") instanceof Number num) {
                    timeSec = Math.max(5, num.intValue());
                }
                String diff = q.get("difficulty") != null ? String.valueOf(q.get("difficulty")) : "medium";
                intelligenceService.recordEvidence(
                        user.getId(),
                        topic,
                        qType,
                        "assessment",
                        assessmentId,
                        isCorrect,
                        isCorrect ? 100.0 : 0.0,
                        diff,
                        timeSec,
                        isCorrect ? null : "Incorrect " + topic + " response",
                        feedback
                );
            }
        }

        // Strictly deterministic accuracy-based scoring (0 correct = 0%, N/N = 100%).
        // Answer changes are preserved as informational telemetry only and never inflate or penalize factual marks.
        double accuracyScore = questions.isEmpty() ? 0.0 : ((double) correctCount / questions.size()) * 100.0;
        double overallScore = Math.round(accuracyScore * 10.0) / 10.0;

        // Update User's readiness score in the database
        double currentReadiness = user.getReadinessScore();
        double newReadiness;
        if (currentReadiness <= 5.0) {
            // Initial calibration directly from assessment performance
            newReadiness = overallScore;
        } else {
            // Adaptive weighted average: 65% existing track record + 35% recent assessment performance
            newReadiness = Math.round((currentReadiness * 0.65 + overallScore * 0.35) * 10.0) / 10.0;
        }
        newReadiness = Math.max(0.0, Math.min(100.0, newReadiness));
        double readinessDelta = Math.round((newReadiness - currentReadiness) * 10.0) / 10.0;
        try {
            jdbcTemplate.update("UPDATE users SET readiness_score = ?, updated_at = NOW() WHERE id = ?", newReadiness, user.getId());
            user.setReadinessScore(newReadiness);
        } catch (Exception ignored) {}

        Map<String, Object> submissionPayload = new LinkedHashMap<>();
        submissionPayload.put("answers", answers);
        submissionPayload.put("answerStats", answerStats);
        submissionPayload.put("questionResults", questionResults);
        submissionPayload.put("submittedAt", OffsetDateTime.now().toString());

        session.setSubmission(submissionPayload);
        session.setScore(overallScore);
        session.setStatus("completed");
        session.setWeakSpots(detectedWeakSpots);
        session.setSubmittedAt(OffsetDateTime.now());

        List<Map<String, Object>> recommendations = new ArrayList<>();
        for (String ws : detectedWeakSpots) {
            recommendations.add(Map.of(
                    "topic", ws,
                    "action", "Review fundamental problem patterns in " + ws + " and complete 2 targeted drills in Coding Lab.",
                    "reason", "Assessment identified uncertainty on " + ws + " invariant properties and time complexity bounds."
            ));
        }
        if (recommendations.isEmpty()) {
            recommendations.add(Map.of(
                    "topic", "All Evaluated Topics",
                    "action", "Advance to hard-level problem variations and start timed mock interview simulations.",
                    "reason", "All assessment questions were answered accurately with optimal reasoning."
            ));
        }
        session.setRecommendations(recommendations);

        // Generate Recommended Revised Plan proposal (retaining student authority)
        Map<String, Object> recommendedPlan = new LinkedHashMap<>();
        recommendedPlan.put("sourceAssessmentId", assessmentId.toString());
        recommendedPlan.put("assessmentScore", overallScore);
        recommendedPlan.put("previousReadinessScore", currentReadiness);
        recommendedPlan.put("focusShift", detectedWeakSpots.isEmpty()
                ? "Accelerated Polish Track"
                : "Targeted Remediation on " + String.join(", ", detectedWeakSpots));
        recommendedPlan.put("rationale", detectedWeakSpots.isEmpty()
                ? String.format("With a %d%% score, your core concepts are verified. We recommend accelerating your roadmap towards advanced system design and hard-difficulty DSA questions.", Math.round(overallScore))
                : String.format("Assessment highlighted gaps in %s. We recommend adapting your daily tasks to include high-yield reinforcement problems for these topics.", String.join(", ", detectedWeakSpots)));
        recommendedPlan.put("recommendedTopics", detectedWeakSpots.isEmpty() ? List.of("Dynamic Programming", "System Design", "Trie") : detectedWeakSpots);

        // If baseline assessment, calculate per-topic diagnostic scores and finalize prep plan
        boolean isBaseline = session.getMetadata() != null &&
                (Boolean.TRUE.equals(session.getMetadata().get("isBaseline")) || "baseline".equalsIgnoreCase(String.valueOf(session.getMetadata().get("assessmentScope"))));

        Map<String, Double> topicScores = new LinkedHashMap<>();
        Map<String, Integer> topicTotal = new LinkedHashMap<>();
        Map<String, Integer> topicCorrect = new LinkedHashMap<>();

        for (Map<String, Object> qr : questionResults) {
            String topic = (String) qr.get("topic");
            if (topic != null) {
                topicTotal.put(topic, topicTotal.getOrDefault(topic, 0) + 1);
                if (Boolean.TRUE.equals(qr.get("correct"))) {
                    topicCorrect.put(topic, topicCorrect.getOrDefault(topic, 0) + 1);
                }
            }
        }
        for (String t : topicTotal.keySet()) {
            int tot = topicTotal.get(t);
            int cor = topicCorrect.getOrDefault(t, 0);
            topicScores.put(t, Math.round(((double) cor / tot) * 100.0 * 10.0) / 10.0);
        }

        Map<String, Object> meta = session.getMetadata() != null ? new HashMap<>(session.getMetadata()) : new HashMap<>();
        meta.put("recommendedPlan", recommendedPlan);
        meta.put("newReadinessScore", newReadiness);
        meta.put("readinessDelta", readinessDelta);
        meta.put("topicScores", topicScores);
        meta.put("isBaseline", isBaseline);

        if (isBaseline && session.getPlanId() != null) {
            try {
                aiService.finalizePlanAfterBaseline(
                        user,
                        session.getPlanId(),
                        session.getId(),
                        topicScores,
                        detectedWeakSpots
                );
                meta.put("calibratedPlanId", session.getPlanId().toString());
                meta.put("calibratedPlanStatus", "plan_ready");
            } catch (Exception ex) {
                System.err.println("[AssessmentService] finalizePlanAfterBaseline failed: " + ex.getMessage());
            }
        }
        session.setMetadata(meta);

        return assessmentRepository.updateSession(assessmentId, user.getId(), session)
                .orElseThrow(() -> new AppException("Failed to update assessment session.", HttpStatus.INTERNAL_SERVER_ERROR));
    }

    public Map<String, Object> applyPlanUpdate(User user, UUID assessmentId) {
        AssessmentSession session = assessmentRepository.findById(assessmentId, user.getId())
                .orElseThrow(() -> new AppException("Assessment session not found.", HttpStatus.NOT_FOUND));

        Map<String, Object> activePlan = aiService.getLatestPrepPlan(user);
        List<String> weakSpots = session.getWeakSpots() != null ? session.getWeakSpots() : List.of();

        // If weak spots exist, prioritize them in the new target topics
        List<String> updatedTargetTopics = new ArrayList<>(weakSpots);
        if (activePlan != null && activePlan.get("targetTopics") instanceof List<?> list) {
            for (Object item : list) {
                String t = String.valueOf(item);
                if (!updatedTargetTopics.contains(t)) {
                    updatedTargetTopics.add(t);
                }
            }
        }
        if (updatedTargetTopics.isEmpty()) {
            updatedTargetTopics = List.of("Advanced Dynamic Programming", "Distributed Systems", "Graph Algorithms");
        }

        Map<String, Object> planReq = new LinkedHashMap<>();
        planReq.put("targetRole", activePlan != null ? activePlan.get("targetRole") : user.getTargetRole());
        planReq.put("companyKey", activePlan != null ? activePlan.getOrDefault("companyKey", "custom") : "custom");
        planReq.put("customCompanyName", activePlan != null ? activePlan.get("customCompanyName") : "Target Company");
        planReq.put("timePerDay", activePlan != null ? activePlan.getOrDefault("timePerDay", 120) : 120);
        planReq.put("durationMonths", activePlan != null ? activePlan.getOrDefault("durationMonths", 1) : 1);
        planReq.put("preferredLanguage", activePlan != null ? activePlan.getOrDefault("preferredLanguage", "english") : "english");
        planReq.put("targetTopics", updatedTargetTopics);

        Map<String, Object> updatedPlan = aiService.createAndPersistPlan(user, planReq);

        return Map.of(
                "session", session,
                "updatedPlan", updatedPlan,
                "weakSpots", weakSpots,
                "score", session.getScore() != null ? session.getScore() : 0.0
        );
    }

    private static String cleanAnswerString(String s) {
        return s.replaceAll("[^a-zA-Z0-9()]", "").toLowerCase().trim();
    }

    private String resolveAssessmentRoleKey(String targetRole) {
        String r = targetRole == null ? "" : targetRole.toLowerCase(Locale.ROOT).trim();
        if (r.contains("data analyst") || r.contains("business analyst") || r.contains("bi ") || r.contains("analytics")) return "data_analyst";
        if (r.contains("data eng") || r.contains("etl") || r.contains("warehouse")) return "data_engineer";
        if (r.contains("ai") || r.contains("machine learning") || r.contains("ml") || r.contains("deep learning") || r.contains("data sci") || r.contains("nlp") || r.contains("llm")) return "ai_engineer";
        if (r.contains("devops") || r.contains("sre") || r.contains("cloud") || r.contains("infra") || r.contains("kubernetes")) return "devops_engineer";
        if (r.contains("security") || r.contains("cyber") || r.contains("appsec") || r.contains("infosec")) return "security_engineer";
        if (r.contains("qa") || r.contains("sdet") || r.contains("test eng") || r.contains("quality")) return "qa_engineer";
        if (r.contains("android") || r.contains("ios") || r.contains("mobile") || r.contains("flutter") || r.contains("kotlin")) return "mobile_engineer";
        if (r.contains("full stack") || r.contains("fullstack") || r.contains("full-stack")) return "full_stack";
        if (r.contains("front") || r.contains("react") || r.contains("ui") || r.contains("web")) return "frontend_engineer";
        if (r.contains("back") || r.contains("systems") || r.contains("distributed") || r.contains("platform") || r.contains("api")) return "backend_engineer";
        return "software_engineer";
    }

    private Map<String, Object> dynamicMcq(String topic, String prompt, List<String> options, String correctLetter, String difficulty, int avgMin) {
        List<Map<String, String>> choices = new ArrayList<>();
        for (String opt : options) {
            String label = opt.substring(0, 1).toUpperCase(Locale.ROOT);
            String text = opt.length() > 3 ? opt.substring(3).trim() : opt;
            choices.add(new LinkedHashMap<>(Map.of("id", label.toLowerCase(Locale.ROOT), "label", label, "text", text)));
        }
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("type", "mcq");
        q.put("topic", topic);
        q.put("prompt", prompt);
        q.put("question", prompt);
        q.put("options", new ArrayList<>(options));
        q.put("choices", choices);
        q.put("correctAnswer", correctLetter.toLowerCase(Locale.ROOT));
        q.put("averageTimeMinutes", avgMin);
        q.put("difficulty", difficulty);
        return q;
    }

    private Map<String, Object> dynamicFillBlank(String topic, String prompt, String placeholder, String correct, List<String> accepted, String difficulty) {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("type", "fill_blank");
        q.put("topic", topic);
        q.put("prompt", prompt);
        q.put("placeholder", placeholder);
        q.put("correctAnswer", correct);
        q.put("acceptedAnswers", accepted);
        q.put("averageTimeMinutes", 2);
        q.put("difficulty", difficulty);
        return q;
    }

    private Map<String, Object> dynamicOrdering(String topic, String prompt, List<Map<String, String>> items, List<String> correctOrder, String difficulty) {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("type", "ordering");
        q.put("topic", topic);
        q.put("prompt", prompt);
        q.put("items", items);
        q.put("correctOrder", correctOrder);
        q.put("averageTimeMinutes", 3);
        q.put("difficulty", difficulty);
        return q;
    }

    private Map<String, Object> dynamicCoding(String topic, String title, int lcNumber, String slug, String difficulty, String prompt) {
        String url = "https://leetcode.com/problems/" + slug + "/";
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("type", "coding");
        q.put("topic", topic);
        q.put("prompt", prompt);
        q.put("taskTitle", title);
        q.put("referenceLabel", "LeetCode #" + lcNumber);
        q.put("referenceUrl", url);
        q.put("leetcodeNumber", lcNumber);
        q.put("averageTimeMinutes", 15);
        q.put("difficulty", difficulty);
        return q;
    }

    private void shuffleMcqChoices(Map<String, Object> q, Random rng) {
        Object rawChoices = q.get("choices");
        if (!(rawChoices instanceof List<?> list) || list.size() < 2) return;
        String origCorrect = String.valueOf(q.get("correctAnswer")).trim().toLowerCase(Locale.ROOT);
        List<Map<String, String>> copied = new ArrayList<>();
        String correctText = null;
        for (Object c : list) {
            if (c instanceof Map<?, ?> cm) {
                String cid = String.valueOf(cm.get("id")).toLowerCase(Locale.ROOT);
                String ctext = String.valueOf(cm.get("text"));
                if (cid.equals(origCorrect)) correctText = ctext;
                copied.add(new LinkedHashMap<>(Map.of("id", cid, "text", ctext)));
            }
        }
        if (correctText == null) return;
        Collections.shuffle(copied, rng);
        String[] letters = {"a", "b", "c", "d", "e", "f"};
        List<Map<String, String>> newChoices = new ArrayList<>();
        List<String> newOptions = new ArrayList<>();
        String newCorrect = origCorrect;
        for (int i = 0; i < copied.size() && i < letters.length; i++) {
            String letter = letters[i];
            String label = letter.toUpperCase(Locale.ROOT);
            String text = copied.get(i).get("text");
            if (text.equals(correctText)) newCorrect = letter;
            newChoices.add(Map.of("id", letter, "label", label, "text", text));
            newOptions.add(label + ". " + text);
        }
        q.put("choices", newChoices);
        q.put("options", newOptions);
        q.put("correctAnswer", newCorrect);
    }

    private List<Map<String, Object>> buildQuestionsForType(String type, List<String> targetTopics, Map<String, Object> activePlan) {
        String role = activePlan != null && activePlan.get("targetRole") != null ? String.valueOf(activePlan.get("targetRole")) : "Software Engineer";
        return buildQuestionsForType(type, targetTopics, activePlan, role, System.nanoTime());
    }

    public List<Map<String, Object>> buildQuestionsForType(
            String type,
            List<String> targetTopics,
            Map<String, Object> activePlan,
            String targetRole,
            long sessionSeed
    ) {
        String normalizedType = type != null ? type.toLowerCase(Locale.ROOT).trim() : "mcq";
        String roleKey = resolveAssessmentRoleKey(targetRole);
        Random rng = new Random(sessionSeed);
        List<Map<String, Object>> bank = new ArrayList<>();

        if ("ordering".equals(normalizedType)) {
            switch (roleKey) {
                case "data_analyst" -> {
                    bank.add(dynamicOrdering("SQL Execution Order", "Arrange the logical execution order of clauses inside an SQL query:",
                            List.of(Map.of("id", "s1", "text", "FROM / JOIN resolves tables"), Map.of("id", "s2", "text", "WHERE filters individual rows"), Map.of("id", "s3", "text", "GROUP BY / HAVING aggregates groups"), Map.of("id", "s4", "text", "SELECT, ORDER BY, LIMIT return final output")),
                            List.of("s1", "s2", "s3", "s4"), "medium"));
                    bank.add(dynamicOrdering("A/B Test Lifecycle", "Arrange the stages of a reliable product A/B experiment:",
                            List.of(Map.of("id", "a1", "text", "Define hypothesis, primary KPI, and guardrails"), Map.of("id", "a2", "text", "Compute required sample size and test duration"), Map.of("id", "a3", "text", "Randomly assign users and collect exposure logs"), Map.of("id", "a4", "text", "Check sample ratio mismatch and compute confidence intervals")),
                            List.of("a1", "a2", "a3", "a4"), "medium"));
                    bank.add(dynamicOrdering("Data Cleaning Pipeline", "Order the steps for preparing raw CSV sales logs for executive dashboards:",
                            List.of(Map.of("id", "c1", "text", "Audit schema, types, and row counts"), Map.of("id", "c2", "text", "Deduplicate keys and handle NULL/missing values"), Map.of("id", "c3", "text", "Validate outliers against business rules"), Map.of("id", "c4", "text", "Aggregate KPIs and reconcile totals")),
                            List.of("c1", "c2", "c3", "c4"), "easy"));
                }
                case "ai_engineer" -> {
                    bank.add(dynamicOrdering("ML Training Pipeline", "Arrange the safe workflow to prevent data leakage in supervised ML:",
                            List.of(Map.of("id", "m1", "text", "Split raw data into train, validation, and held-out test sets"), Map.of("id", "m2", "text", "Fit scalers/encoders on the training split only"), Map.of("id", "m3", "text", "Tune hyperparameters against validation metrics"), Map.of("id", "m4", "text", "Run a single unbiased evaluation on the test set")),
                            List.of("m1", "m2", "m3", "m4"), "medium"));
                    bank.add(dynamicOrdering("RAG Pipeline Flow", "Order the runtime stages of a Retrieval-Augmented Generation query:",
                            List.of(Map.of("id", "r1", "text", "Embed the user query into a vector"), Map.of("id", "r2", "text", "Retrieve top-K relevant chunks via vector/hybrid search"), Map.of("id", "r3", "text", "Rerank and pack grounded context with citations"), Map.of("id", "r4", "text", "Generate response and verify groundedness")),
                            List.of("r1", "r2", "r3", "r4"), "medium"));
                    bank.add(dynamicOrdering("Transformer Attention", "Order the operations inside scaled dot-product self-attention:",
                            List.of(Map.of("id", "t1", "text", "Project input embeddings into Q, K, and V matrices"), Map.of("id", "t2", "text", "Compute QK^T similarity scores and divide by sqrt(d_k)"), Map.of("id", "t3", "text", "Apply causal mask (if decoder) and softmax"), Map.of("id", "t4", "text", "Multiply attention weights by V")),
                            List.of("t1", "t2", "t3", "t4"), "hard"));
                }
                case "backend_engineer", "full_stack" -> {
                    bank.add(dynamicOrdering("Cache-Aside Read", "Order the cache-aside read path for a high-read API endpoint:",
                            List.of(Map.of("id", "ca1", "text", "Check Redis cache for key"), Map.of("id", "ca2", "text", "On cache miss, query PostgreSQL"), Map.of("id", "ca3", "text", "Write serialized result to Redis with jittered TTL"), Map.of("id", "ca4", "text", "Return response to client")),
                            List.of("ca1", "ca2", "ca3", "ca4"), "easy"));
                    bank.add(dynamicOrdering("HTTP Request Lifecycle", "Order what happens for an authenticated HTTPS POST request:",
                            List.of(Map.of("id", "h1", "text", "DNS lookup, TCP handshake, and TLS negotiation"), Map.of("id", "h2", "text", "Security filter validates JWT/session and RBAC"), Map.of("id", "h3", "text", "Service runs transactional business logic"), Map.of("id", "h4", "text", "Controller serializes JSON response with status code")),
                            List.of("h1", "h2", "h3", "h4"), "medium"));
                    bank.add(dynamicOrdering("SQL Query Execution", "Arrange the physical execution sequence of clauses in an SQL relational engine:",
                            List.of(Map.of("id", "s1", "text", "FROM / JOIN clauses build source rows"), Map.of("id", "s2", "text", "WHERE filters individual candidate rows"), Map.of("id", "s3", "text", "GROUP BY / HAVING aggregates and filters groups"), Map.of("id", "s4", "text", "SELECT, ORDER BY, and LIMIT finalize output")),
                            List.of("s1", "s2", "s3", "s4"), "medium"));
                }
                case "frontend_engineer" -> {
                    bank.add(dynamicOrdering("Browser Event Loop", "Order execution inside one JavaScript event loop tick:",
                            List.of(Map.of("id", "e1", "text", "Execute current synchronous call stack"), Map.of("id", "e2", "text", "Drain all queued Promise microtasks"), Map.of("id", "e3", "text", "Perform layout/paint frame updates if scheduled"), Map.of("id", "e4", "text", "Run the next setTimeout macrotask")),
                            List.of("e1", "e2", "e3", "e4"), "medium"));
                    bank.add(dynamicOrdering("Critical Rendering Path", "Order the browser steps from HTML bytes to pixels on screen:",
                            List.of(Map.of("id", "cr1", "text", "Parse HTML into DOM and CSS into CSSOM"), Map.of("id", "cr2", "text", "Combine DOM and CSSOM into Render Tree"), Map.of("id", "cr3", "text", "Compute Layout geometry"), Map.of("id", "cr4", "text", "Paint layers and composite on GPU")),
                            List.of("cr1", "cr2", "cr3", "cr4"), "medium"));
                    bank.add(dynamicOrdering("React Update Cycle", "Order what happens when a user clicks a button triggering setState:",
                            List.of(Map.of("id", "ru1", "text", "Enqueue state update inside event handler"), Map.of("id", "ru2", "text", "Re-render component to produce next virtual element tree"), Map.of("id", "ru3", "text", "Reconcile fiber diff against previous tree"), Map.of("id", "ru4", "text", "Commit minimal DOM mutations and run useEffect")),
                            List.of("ru1", "ru2", "ru3", "ru4"), "medium"));
                }
                case "devops_engineer" -> {
                    bank.add(dynamicOrdering("Canary Rollout", "Order the safe progressive deployment stages for a production release:",
                            List.of(Map.of("id", "cn1", "text", "Build immutable image and pass CI tests"), Map.of("id", "cn2", "text", "Route 5% traffic to canary pods"), Map.of("id", "cn3", "text", "Verify p99 latency and error budget SLOs"), Map.of("id", "cn4", "text", "Promote to 100% traffic or auto-rollback")),
                            List.of("cn1", "cn2", "cn3", "cn4"), "medium"));
                    bank.add(dynamicOrdering("Incident Response", "Order the SRE steps during a live outage:",
                            List.of(Map.of("id", "ir1", "text", "Detect alert and assess user blast radius"), Map.of("id", "ir2", "text", "Mitigate immediately (rollback/scale/reroute)"), Map.of("id", "ir3", "text", "Confirm recovery against SLIs and communicate status"), Map.of("id", "ir4", "text", "Run blameless postmortem with preventive actions")),
                            List.of("ir1", "ir2", "ir3", "ir4"), "easy"));
                }
                default -> {
                    bank.add(dynamicOrdering("Dynamic Programming Flow", "Arrange the sequential steps to solve an optimization problem using Dynamic Programming:",
                            List.of(Map.of("id", "step1", "text", "Characterize optimal substructure and subproblem boundaries"), Map.of("id", "step2", "text", "Define state recurrence relation and transitions"), Map.of("id", "step3", "text", "Establish base cases and memoization/DP table"), Map.of("id", "step4", "text", "Compute values iteratively or with memoization")),
                            List.of("step1", "step2", "step3", "step4"), "medium"));
                    bank.add(dynamicOrdering("Binary Search Invariant", "Arrange the order of operations when executing a monotonic binary search:",
                            List.of(Map.of("id", "b1", "text", "Verify the domain satisfies monotonic order"), Map.of("id", "b2", "text", "Initialize low = 0 and high = N - 1"), Map.of("id", "b3", "text", "Compute mid = low + (high - low) / 2"), Map.of("id", "b4", "text", "Shrink interval strictly using predicate")),
                            List.of("b1", "b2", "b3", "b4"), "easy"));
                    bank.add(dynamicOrdering("SQL Query Execution", "Arrange the physical execution sequence of clauses in an SQL relational engine:",
                            List.of(Map.of("id", "s1", "text", "FROM / JOIN clauses identify source tables"), Map.of("id", "s2", "text", "WHERE filters individual candidate rows"), Map.of("id", "s3", "text", "GROUP BY / HAVING aggregates rows and filters groups"), Map.of("id", "s4", "text", "SELECT, ORDER BY, and LIMIT finalize output")),
                            List.of("s1", "s2", "s3", "s4"), "medium"));
                }
            }
            Collections.shuffle(bank, rng);
            int limit = Math.min(3, bank.size());
            List<Map<String, Object>> selected = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "q" + (i + 1));
                q.put("targetRole", targetRole);
                selected.add(q);
            }
            return selected;
        }

        if ("coding".equals(normalizedType)) {
            switch (roleKey) {
                case "data_analyst" -> {
                    bank.add(dynamicCoding("SQL Joins & Reporting", "Combine Two Tables", 175, "combine-two-tables", "easy",
                            "Report firstName, lastName, city, and state for every Person using LEFT JOIN so missing addresses return NULL."));
                    bank.add(dynamicCoding("SQL Subqueries & NULL Safety", "Second Highest Salary", 176, "second-highest-salary", "medium",
                            "Return the second highest distinct salary from Employee, or NULL if no second distinct salary exists."));
                    bank.add(dynamicCoding("SQL Aggregation", "Duplicate Emails", 182, "duplicate-emails", "easy",
                            "Report all duplicate email addresses using GROUP BY and HAVING COUNT(*) > 1."));
                }
                case "data_engineer" -> {
                    bank.add(dynamicCoding("SQL Subqueries & NULL Safety", "Second Highest Salary", 176, "second-highest-salary", "medium",
                            "Find the second highest distinct salary safely handling duplicate ties and NULL fallback."));
                    bank.add(dynamicCoding("SQL Conditional Aggregation", "Monthly Transactions I", 1193, "monthly-transactions-i", "medium",
                            "Aggregate monthly transaction counts, approved counts, and sums per country cleanly."));
                    bank.add(dynamicCoding("Intervals & Windows", "Merge Intervals", 56, "merge-intervals", "medium",
                            "Merge overlapping batch-window intervals in O(N log N) time."));
                }
                case "ai_engineer" -> {
                    bank.add(dynamicCoding("Matrix & Binary Search", "Search a 2D Matrix", 74, "search-a-2d-matrix", "medium",
                            "Search for a target in a sorted m x n feature matrix in O(log(m * n)) time."));
                    bank.add(dynamicCoding("In-Place Matrix Transform", "Rotate Image", 48, "rotate-image", "medium",
                            "Rotate an n x n image matrix 90 degrees clockwise in-place with O(1) extra space."));
                    bank.add(dynamicCoding("Optimization & Subarrays", "Maximum Subarray", 53, "maximum-subarray", "medium",
                            "Find the contiguous subarray with the maximum sum using Kadane's O(N) algorithm."));
                }
                case "frontend_engineer" -> {
                    bank.add(dynamicCoding("Stack & Parsing", "Valid Parentheses", 20, "valid-parentheses", "easy",
                            "Verify nested brackets '()[]{}' are balanced in O(N) time and space."));
                    bank.add(dynamicCoding("Sliding Window", "Longest Substring Without Repeating Characters", 3, "longest-substring-without-repeating-characters", "medium",
                            "Compute the length of the longest substring with unique characters in O(N) time."));
                    bank.add(dynamicCoding("Strings & Two Pointers", "String Compression", 443, "string-compression", "medium",
                            "Compress consecutive duplicate characters in-place using O(1) auxiliary space."));
                }
                case "backend_engineer", "full_stack" -> {
                    bank.add(dynamicCoding("System Design Data Structures", "LRU Cache", 146, "lru-cache", "medium",
                            "Design an LRU Cache supporting O(1) get and put using a hash map and doubly linked list."));
                    bank.add(dynamicCoding("Intervals & Scheduling", "Merge Intervals", 56, "merge-intervals", "medium",
                            "Merge overlapping time intervals cleanly in O(N log N) time."));
                    bank.add(dynamicCoding("Hashing & Lookup", "Two Sum", 1, "two-sum", "easy",
                            "Return indices of two numbers adding up to target in O(N) time."));
                }
                case "devops_engineer" -> {
                    bank.add(dynamicCoding("Log Windows & Intervals", "Merge Intervals", 56, "merge-intervals", "medium",
                            "Merge overlapping deployment/outage windows in O(N log N) time."));
                    bank.add(dynamicCoding("Graph Dependencies", "Number of Islands", 200, "number-of-islands", "medium",
                            "Count connected service clusters in a 2D topology grid using BFS/DFS."));
                    bank.add(dynamicCoding("Config Validation", "Valid Parentheses", 20, "valid-parentheses", "easy",
                            "Validate balanced delimiters in config expressions strictly in O(N) time."));
                }
                default -> {
                    bank.add(dynamicCoding("Arrays & Hash Table", "Two Sum", 1, "two-sum", "easy",
                            "Return indices of two numbers summing to target in O(N) time."));
                    bank.add(dynamicCoding("Binary Search", "Binary Search", 704, "binary-search", "easy",
                            "Find target index in a sorted array in O(log N) time."));
                    bank.add(dynamicCoding("Linked Lists", "Reverse Linked List", 206, "reverse-linked-list", "easy",
                            "Reverse a singly linked list iteratively in O(N) time and O(1) space."));
                    bank.add(dynamicCoding("SQL Joins", "Combine Two Tables", 175, "combine-two-tables", "easy",
                            "Combine Person and Address tables via LEFT JOIN preserving NULL addresses."));
                }
            }
            Collections.shuffle(bank, rng);
            int limit = Math.min(2, bank.size());
            List<Map<String, Object>> selected = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "q" + (i + 1));
                q.put("targetRole", targetRole);
                selected.add(q);
            }
            return selected;
        }

        if ("fill_blank".equals(normalizedType)) {
            switch (roleKey) {
                case "data_analyst" -> {
                    bank.add(dynamicFillBlank("SQL Aggregation", "The SQL clause that filters grouped aggregates AFTER GROUP BY executes is _____.", "e.g. HAVING", "HAVING", List.of("HAVING"), "easy"));
                    bank.add(dynamicFillBlank("SQL Window Functions", "The window function that assigns consecutive ranks without gaps after ties is _____.", "e.g. DENSE_RANK", "DENSE_RANK", List.of("DENSE_RANK", "DENSE_RANK()"), "medium"));
                    bank.add(dynamicFillBlank("Statistics", "For heavily skewed salary data with extreme outliers, the most robust central tendency measure is the _____.", "e.g. Median", "Median", List.of("Median", "50th percentile"), "easy"));
                    bank.add(dynamicFillBlank("SQL Joins", "To keep every row from the left table even when no matching row exists on the right, use a _____.", "e.g. LEFT JOIN", "LEFT JOIN", List.of("LEFT JOIN", "LEFT OUTER JOIN"), "easy"));
                    bank.add(dynamicFillBlank("Experimentation", "A p-value below the chosen significance threshold alpha (e.g. 0.05) leads us to reject the _____ hypothesis.", "e.g. null", "null", List.of("null", "H0", "null hypothesis"), "medium"));
                }
                case "ai_engineer" -> {
                    bank.add(dynamicFillBlank("Transformers", "Standard self-attention scales with sequence length N as _____ in both time and memory.", "e.g. O(N^2)", "O(N^2)", List.of("O(N^2)", "O(n2)", "quadratic"), "medium"));
                    bank.add(dynamicFillBlank("Regularization", "The regularization penalty that drives irrelevant feature weights exactly to zero is _____.", "e.g. L1", "L1", List.of("L1", "Lasso", "L1 regularization"), "medium"));
                    bank.add(dynamicFillBlank("Evaluation", "On a 99:1 imbalanced fraud dataset, prefer Precision-Recall AUC or _____ over raw accuracy.", "e.g. F1", "F1", List.of("F1", "F1 score", "Recall"), "easy"));
                    bank.add(dynamicFillBlank("Optimization", "Updating model parameters in the opposite direction of the loss gradient is called _____.", "e.g. gradient descent", "gradient descent", List.of("gradient descent", "SGD"), "easy"));
                    bank.add(dynamicFillBlank("RAG", "To verify whether a RAG failure occurred during document lookup rather than text generation, evaluate _____ at K.", "e.g. Recall", "Recall", List.of("Recall", "Recall@K", "MRR"), "medium"));
                }
                case "backend_engineer", "full_stack" -> {
                    bank.add(dynamicFillBlank("HTTP Semantics", "The HTTP status code returned when a caller is authenticated but lacks permission is _____.", "e.g. 403", "403", List.of("403", "403 Forbidden", "Forbidden"), "easy"));
                    bank.add(dynamicFillBlank("Database Indexing", "PostgreSQL's default index data structure suited for equality and range scans is a _____.", "e.g. B-Tree", "B-Tree", List.of("B-Tree", "B+Tree", "BTree", "B-tree"), "easy"));
                    bank.add(dynamicFillBlank("APIs & Reliability", "To ensure client payment retries never charge twice, endpoints enforce an _____ key.", "e.g. idempotency", "idempotency", List.of("idempotency", "idempotent"), "medium"));
                    bank.add(dynamicFillBlank("ACID Properties", "In ACID, _____ guarantees committed data survives crashes and power failures.", "e.g. Durability", "Durability", List.of("Durability"), "easy"));
                    bank.add(dynamicFillBlank("Caching", "When a hot cache key expires and concurrent requests hammer the DB, it is called a cache _____.", "e.g. stampede", "stampede", List.of("stampede", "thundering herd"), "medium"));
                }
                case "frontend_engineer" -> {
                    bank.add(dynamicFillBlank("Event Loop", "Promise `.then()` callbacks execute in the _____ queue before the next setTimeout macrotask.", "e.g. microtask", "microtask", List.of("microtask", "microtasks"), "medium"));
                    bank.add(dynamicFillBlank("Core Web Vitals", "The Core Web Vital measuring visual stability (unexpected layout shifts) is _____.", "e.g. CLS", "CLS", List.of("CLS", "Cumulative Layout Shift"), "easy"));
                    bank.add(dynamicFillBlank("Core Web Vitals", "The Core Web Vital measuring responsiveness to user interactions is _____.", "e.g. INP", "INP", List.of("INP", "Interaction to Next Paint"), "medium"));
                    bank.add(dynamicFillBlank("CSS Performance", "Animating `opacity` and _____ runs on the GPU compositor without triggering layout reflow.", "e.g. transform", "transform", List.of("transform"), "easy"));
                    bank.add(dynamicFillBlank("React", "Never use array _____ as a React `key` on lists that can be reordered or filtered.", "e.g. index", "index", List.of("index", "indices"), "easy"));
                }
                default -> {
                    bank.add(dynamicFillBlank("Binary Search", "In a binary search on a sorted array of size N, worst-case comparisons grow as _____.", "e.g. O(log N)", "O(log N)", List.of("O(log N)", "O(log n)", "log N"), "easy"));
                    bank.add(dynamicFillBlank("Hash Tables", "Average-case lookup and insertion time in a well-distributed hash map is _____.", "e.g. O(1)", "O(1)", List.of("O(1)", "constant"), "easy"));
                    bank.add(dynamicFillBlank("Graph Traversal", "The graph traversal algorithm that finds the shortest path in an unweighted graph using a Queue is _____.", "e.g. BFS or Breadth-First Search", "BFS", List.of("BFS", "Breadth-First Search", "Breadth First Search"), "easy"));
                    bank.add(dynamicFillBlank("SQL & Database", "In SQL relational databases, the clause used to filter rows AFTER aggregation by GROUP BY is _____.", "e.g. HAVING", "HAVING", List.of("HAVING"), "easy"));
                    bank.add(dynamicFillBlank("Dynamic Programming", "A problem requires optimal substructure and overlapping _____ to benefit from DP.", "e.g. subproblems", "subproblems", List.of("subproblems", "sub-problems"), "easy"));
                }
            }
            Collections.shuffle(bank, rng);
            int limit = Math.min(4, bank.size());
            List<Map<String, Object>> selected = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "q" + (i + 1));
                q.put("targetRole", targetRole);
                selected.add(q);
            }
            return selected;
        }

        // Default: Role-tailored randomized MCQ Sprint (banks of 5-6 -> pick 4 + shuffle choices)
        switch (roleKey) {
            case "data_analyst" -> {
                bank.add(dynamicMcq("SQL Filtering", "Which SQL clause filters grouped rows AFTER GROUP BY runs?", List.of("A. WHERE", "B. HAVING", "C. ORDER BY", "D. DISTINCT"), "b", "easy", 2));
                bank.add(dynamicMcq("SQL Window Functions", "When two rows tie for 1st place, what rank does DENSE_RANK() give the next lower value?", List.of("A. 1", "B. 2", "C. 3", "D. NULL"), "b", "medium", 2));
                bank.add(dynamicMcq("Statistics", "Which metric resists distortion from extreme outliers in right-skewed income data?", List.of("A. Mean", "B. Median", "C. Variance", "D. Range"), "b", "easy", 2));
                bank.add(dynamicMcq("Experimentation", "What causes a Sample Ratio Mismatch (SRM) warning in an A/B test?", List.of("A. Observed traffic split deviates significantly from intended randomization ratio", "B. Control outperforms treatment", "C. Dashboard loads slowly", "D. p-value is below 0.05"), "a", "medium", 2));
                bank.add(dynamicMcq("SQL Joins", "Putting a right-table filter inside the WHERE clause after a LEFT JOIN typically:", List.of("A. Preserves unmatched NULL rows", "B. Turns the LEFT JOIN effectively into an INNER JOIN by filtering out NULLs", "C. Doubles all row counts", "D. Raises a syntax error"), "b", "medium", 2));
                bank.add(dynamicMcq("BI & Metrics", "Which KPI best captures long-term product value rather than vanity signups?", List.of("A. Total cumulative pageviews", "B. Day-30 cohort retention", "C. Registered email count", "D. Button hover count"), "b", "easy", 2));
            }
            case "data_engineer" -> {
                bank.add(dynamicMcq("Dimensional Modeling", "In a Star Schema, what belongs in a Fact table?", List.of("A. Descriptive user bios", "B. Quantitative measurements and foreign keys to dimensions", "C. Only static lookup enums", "D. Application CSS"), "b", "medium", 2));
                bank.add(dynamicMcq("ETL Reliability", "Why make scheduled batch pipelines idempotent?", List.of("A. So retrying a failed partition produces the exact same target state without duplicates", "B. To remove primary keys", "C. To skip schema checks", "D. To run slower"), "a", "easy", 2));
                bank.add(dynamicMcq("Storage Formats", "Why is Apache Parquet faster than CSV for analytical column aggregations?", List.of("A. Columnar pruning skips unread columns and compresses homogeneous data", "B. Parquet ignores WHERE filters", "C. CSV lacks strings", "D. Parquet runs without CPU"), "a", "medium", 2));
                bank.add(dynamicMcq("Distributed Skew", "What mitigates a hot-key join skew in Apache Spark?", List.of("A. Key salting or broadcast join for small dimensions", "B. Disabling logging", "C. Decreasing partitions to 1", "D. Switching to CSV"), "a", "hard", 3));
                bank.add(dynamicMcq("SCD Type 2", "How does SCD Type 2 keep historical dimension changes?", List.of("A. Overwrites row in place", "B. Inserts a new versioned row with effective start/end dates", "C. Deletes older partitions", "D. Stores changes only in Slack"), "b", "medium", 2));
            }
            case "ai_engineer" -> {
                bank.add(dynamicMcq("Evaluation Metrics", "On a 1% fraud dataset, why is raw accuracy misleading?", List.of("A. Predicting all non-fraud gives 99% accuracy with 0% recall", "B. Accuracy cannot exceed 50%", "C. Fraud datasets have no labels", "D. Softmax removes precision"), "a", "easy", 2));
                bank.add(dynamicMcq("Regularization", "Why does L1 regularization encourage sparse model weights?", List.of("A. Its diamond constraint touches axes at corners, zeroing coefficients", "B. It doubles every gradient", "C. It adds dropout automatically", "D. It forces batch size = 1"), "a", "medium", 2));
                bank.add(dynamicMcq("Transformers", "What is the complexity of standard self-attention with sequence length N?", List.of("A. O(N)", "B. O(N log N)", "C. O(N^2)", "D. O(1)"), "c", "medium", 2));
                bank.add(dynamicMcq("RAG Systems", "How do you isolate whether a RAG hallucination is a retrieval problem?", List.of("A. Measure Recall@K / MRR on retrieved chunks separately from generation faithfulness", "B. Increase temperature to 1.8", "C. Remove citations", "D. Shrink prompt tokens to 20"), "a", "medium", 2));
                bank.add(dynamicMcq("Data Leakage", "Which practice prevents preprocessing data leakage?", List.of("A. Fit scalers on train+test together", "B. Split data first and fit scalers/imputers only on the training fold", "C. Shuffle target labels", "D. Train longer"), "b", "easy", 2));
            }
            case "devops_engineer" -> {
                bank.add(dynamicMcq("Kubernetes", "Failing a readiness probe causes Kubernetes to:", List.of("A. Immediately delete the cluster", "B. Remove the pod from Service endpoints without restarting it", "C. Roll back Terraform state", "D. Change DNS TTL to 0"), "b", "medium", 2));
                bank.add(dynamicMcq("Docker Caching", "Why copy package manifests and install dependencies before copying source code in a Dockerfile?", List.of("A. Cached dependency layers survive code edits, speeding up builds", "B. Docker forbids copying source first", "C. It shrinks RAM to zero", "D. It disables TLS"), "a", "easy", 2));
                bank.add(dynamicMcq("SRE Metrics", "Which describes an SLI vs an SLO?", List.of("A. SLI is the measured signal; SLO is the target threshold over a window", "B. SLO is hardware; SLI is DNS", "C. They are identical legal contracts", "D. SLI only tracks billing"), "a", "easy", 2));
                bank.add(dynamicMcq("Terraform", "Why enable remote state locking?", List.of("A. Prevents concurrent applies from corrupting shared infra state", "B. Compresses Docker images", "C. Speeds up React", "D. Hides logs"), "a", "medium", 2));
                bank.add(dynamicMcq("Rollouts", "Which deployment shifts 5% of live traffic to verify errors before full release?", List.of("A. Recreate", "B. Canary", "C. Cold restore", "D. Single-pod swap"), "b", "easy", 2));
            }
            case "security_engineer" -> {
                bank.add(dynamicMcq("SQL Injection", "Which defense eliminates SQL injection at the query boundary?", List.of("A. Parameterized queries / prepared statements", "B. Blocking uppercase SELECT", "C. Base64 encoding", "D. Client-only validation"), "a", "easy", 2));
                bank.add(dynamicMcq("OAuth 2.1", "What attack does PKCE S256 directly prevent?", List.of("A. Authorization code interception", "B. Memory leaks", "C. CSS layout shifts", "D. DNS caching"), "a", "medium", 2));
                bank.add(dynamicMcq("CSRF", "Does CORS alone stop cross-origin HTML form POST CSRF attacks?", List.of("A. Yes always", "B. No — simple form POSTs bypass preflight; use anti-CSRF tokens and SameSite cookies", "C. Only on HTTP/1", "D. Only on GET"), "b", "medium", 2));
                bank.add(dynamicMcq("Password Hashing", "Why use bcrypt/Argon2 instead of plain SHA-256 for passwords?", List.of("A. Memory-hard salted KDFs resist high-speed GPU brute force", "B. bcrypt allows decrypting passwords", "C. SHA-256 cannot hash ASCII", "D. Argon2 disables HTTPS"), "a", "easy", 2));
                bank.add(dynamicMcq("Access Control", "A logged-in user reading another user's record by changing an ID in the URL is:", List.of("A. IDOR / Broken Object Level Authorization", "B. Clickjacking", "C. DNS rebinding", "D. Buffer overread"), "a", "medium", 2));
            }
            case "frontend_engineer" -> {
                bank.add(dynamicMcq("Event Loop", "In JavaScript, which runs FIRST after the synchronous call stack empties?", List.of("A. setTimeout(..., 0)", "B. Promise microtask queue", "C. requestAnimationFrame next week", "D. Garbage collector"), "b", "medium", 2));
                bank.add(dynamicMcq("React Keys", "Why avoid array index as a React key in reorderable lists?", List.of("A. Indices shift on reorder, causing mismatched component state and DOM nodes", "B. React throws a build error", "C. Numbers fail TypeScript", "D. CSS ignores index keys"), "a", "easy", 2));
                bank.add(dynamicMcq("Performance", "Which properties animate on the compositor without triggering layout/paint?", List.of("A. width and top", "B. transform and opacity", "C. margin and height", "D. border-width and padding"), "b", "easy", 2));
                bank.add(dynamicMcq("Web Vitals", "Which Core Web Vital measures loading performance of the largest visible element?", List.of("A. CLS", "B. LCP", "C. INP", "D. TTFB"), "b", "easy", 2));
                bank.add(dynamicMcq("Accessibility", "Why prefer native `<button>` over `<div onClick>`?", List.of("A. Built-in keyboard activation, focus, and screen-reader button role", "B. Divs cannot render text", "C. Buttons disable CSS", "D. Faster DNS"), "a", "easy", 2));
            }
            case "backend_engineer", "full_stack" -> {
                bank.add(dynamicMcq("Database Indexes", "A composite B-Tree index on (user_id, created_at) best accelerates:", List.of("A. WHERE created_at > ?", "B. WHERE user_id = ? ORDER BY created_at DESC", "C. Full-text LIKE '%abc%'", "D. Unfiltered COUNT(*)"), "b", "medium", 2));
                bank.add(dynamicMcq("HTTP Status", "When a valid JWT user hits an admin-only endpoint, return:", List.of("A. 401 Unauthorized", "B. 403 Forbidden", "C. 302 Found", "D. 500 Internal Error"), "b", "easy", 2));
                bank.add(dynamicMcq("Caching", "Which technique prevents cache stampede when a hot key expires?", List.of("A. Mutex/single-flight refill and jittered TTLs", "B. Removing TTL entirely", "C. Returning HTTP 500", "D. Dropping the database index"), "a", "medium", 2));
                bank.add(dynamicMcq("Transactions", "In PostgreSQL MVCC, what does Isolation guarantee?", List.of("A. Concurrent transactions avoid interfering inconsistently with one another", "B. Disk drives never fail", "C. Queries never use RAM", "D. Passwords are encrypted"), "a", "easy", 2));
                bank.add(dynamicMcq("Idempotency", "How do idempotency keys protect payment POST requests?", List.of("A. Server stores the key and returns the original outcome on retry without double-charging", "B. Client generates a fresh random key per retry", "C. Keys bypass TLS", "D. Server ignores request body"), "a", "medium", 2));
            }
            default -> {
                bank.add(dynamicMcq("Two Pointers", "Optimal auxiliary space to find a target pair in a sorted array using two pointers is:", List.of("A. O(N)", "B. O(1)", "C. O(N log N)", "D. O(N^2)"), "b", "easy", 2));
                bank.add(dynamicMcq("Dynamic Programming", "Which two properties make a problem suited for Dynamic Programming?", List.of("A. Overlapping subproblems and optimal substructure", "B. Strict greedy choice only", "C. Independent divide-and-conquer subproblems", "D. Random transitions"), "a", "medium", 2));
                bank.add(dynamicMcq("Trees & Queues", "Which traversal processes a binary tree level by level using a Queue?", List.of("A. Preorder (DFS)", "B. Inorder (DFS)", "C. Level-order (BFS)", "D. Postorder (DFS)"), "c", "easy", 2));
                bank.add(dynamicMcq("Databases ACID", "In ACID transactions, what does 'Isolation' guarantee?", List.of("A. Concurrent transactions execute without interfering with each other", "B. Committed data survives crashes", "C. All-or-nothing execution", "D. Valid schema constraints"), "a", "medium", 2));
                bank.add(dynamicMcq("Binary Search", "Why write `mid = low + (high - low) / 2` instead of `(low + high) / 2`?", List.of("A. Prevents signed integer overflow on large indices", "B. Cuts runtime to O(1)", "C. Works on unsorted arrays", "D. Removes loop condition"), "a", "easy", 2));
                bank.add(dynamicMcq("Deadlocks", "Which is NOT one of Coffman's four necessary deadlock conditions?", List.of("A. Mutual Exclusion", "B. Hold and Wait", "C. Preemption allowed", "D. Circular Wait"), "c", "easy", 2));
            }
        }

        Collections.shuffle(bank, rng);
        int limit = Math.min(4, bank.size());
        List<Map<String, Object>> selected = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
            q.put("id", "q" + (i + 1));
            q.put("targetRole", targetRole);
            shuffleMcqChoices(q, rng);
            selected.add(q);
        }
        return selected;
    }

    public Map<String, Object> deleteAssessment(User user, UUID assessmentId) {
        int deleted = assessmentRepository.deleteByIdAndUser(assessmentId, user.getId());
        return Map.of("success", true, "deletedCount", deleted, "id", assessmentId.toString());
    }

    public Map<String, Object> clearHistory(User user, List<UUID> sessionIds) {
        int deleted;
        if (sessionIds != null && !sessionIds.isEmpty()) {
            deleted = assessmentRepository.deleteBulkByUser(user.getId(), sessionIds);
        } else {
            deleted = assessmentRepository.deleteAllByUser(user.getId());
        }
        return Map.of("success", true, "deletedCount", deleted);
    }

    public AssessmentSession generateBaselineAssessment(User user, UUID planId, ResearchReport report, Map<String, Object> targetContext) {
        long sessionSeed = System.nanoTime() ^ Objects.hash(user != null ? user.getId() : null, planId);
        List<Map<String, Object>> questions = buildBaselineQuestions(report, sessionSeed);

        AssessmentSession session = new AssessmentSession();
        session.setUserId(user.getId());
        session.setPlanId(planId);
        session.setAssessmentType("mcq");
        session.setDurationMinutes(20);
        session.setStatus("draft");
        session.setQuestions(questions);
        session.setStartedAt(null);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("isBaseline", true);
        metadata.put("assessmentScope", "baseline");
        metadata.put("targetRole", report.targetRole);
        metadata.put("companyName", report.companyName);
        metadata.put("companyKey", report.companyKey);
        metadata.put("seniority", report.seniority);
        metadata.put("diagnosticTopics", report.diagnosticTopics);
        metadata.put("planId", planId.toString());
        CompanyBlueprint bp = report != null ? report.blueprint : null;
        boolean isVerifiedBlueprint = (bp != null && !"standard_sde".equalsIgnoreCase(bp.companyId()));
        boolean isGeneral = !isVerifiedBlueprint || (report != null && Boolean.TRUE.equals(report.evidenceSummary.get("isGeneralGuidance")));
        metadata.put("isGeneralGuidance", isGeneral);
        String companyLabel = (bp != null ? bp.displayName() : (report != null && report.companyName != null ? report.companyName : "Company"));
        metadata.put("guidanceClassification", isGeneral
                ? "General Role Guidance (Unverified Company Specifics)"
                : companyLabel + "-aligned preparation based on public sources");
        metadata.put("disclaimerNotice", isGeneral
                ? "Company specifics could not be independently verified. Questions reflect industry-standard competencies for this seniority tier."
                : "Exercises are practice questions synthesized from public hiring rubrics, technical documentation, and community candidate reports. They are not official employer interview questions.");
        metadata.put("sections", List.of(
                Map.of("id", "A", "title", "Section A: Conceptual Competencies", "type", "mcq", "questionCount", 4, "timeMinutes", 10),
                Map.of("id", "B", "title", "Section B: Algorithmic Implementation", "type", "coding", "questionCount", 1, "timeMinutes", 10)
        ));
        session.setMetadata(metadata);

        return assessmentRepository.createSession(session);
    }

    public List<Map<String, Object>> buildBaselineQuestions(ResearchReport report) {
        return buildBaselineQuestions(report, null);
    }

    public List<Map<String, Object>> buildBaselineQuestions(ResearchReport report, Long sessionSeed) {
        List<Map<String, Object>> questions = new ArrayList<>();
        String role = report != null && report.targetRole != null ? report.targetRole : "Software Development Engineer";
        String roleLower = role.toLowerCase().trim();
        String company = report != null && report.companyName != null ? report.companyName : "Target Company";

        CompanyBlueprint bp = report != null ? report.blueprint : null;
        boolean isVerifiedBlueprint = (bp != null && !"standard_sde".equalsIgnoreCase(bp.companyId()));
        boolean isMicrosoft = isVerifiedBlueprint && "microsoft".equalsIgnoreCase(bp.companyId());

        boolean isGeneralGuidance = !isVerifiedBlueprint || (report != null && Boolean.TRUE.equals(report.evidenceSummary.get("isGeneralGuidance")));
        String companyLabel = (bp != null ? bp.displayName() : company);
        String guidanceClassification = isGeneralGuidance
                ? "General Role Guidance (Unverified Company Specifics)"
                : companyLabel + "-aligned preparation based on public sources";

        boolean isAi = roleLower.contains("ai") || roleLower.contains("machine learning") || roleLower.contains("ml") || roleLower.contains("deep learning") || roleLower.contains("data scientist") || roleLower.contains("nlp") || roleLower.contains("llm");
        boolean isDataAnalyst = roleLower.contains("analyst") || roleLower.contains("bi ") || roleLower.contains("business intelligence") || roleLower.contains("analytics");
        boolean isDataEng = roleLower.contains("data eng") || roleLower.contains("etl") || roleLower.contains("warehouse") || roleLower.contains("analytics eng");
        boolean isSecurity = roleLower.contains("security") || roleLower.contains("cyber") || roleLower.contains("infosec") || roleLower.contains("appsec");
        boolean isQa = roleLower.contains("qa") || roleLower.contains("sdet") || roleLower.contains("test eng") || roleLower.contains("quality");
        boolean isDevops = roleLower.contains("devops") || roleLower.contains("sre") || roleLower.contains("cloud") || roleLower.contains("infra") || roleLower.contains("kubernetes");
        boolean isBackend = !isDevops && (roleLower.contains("backend") || roleLower.contains("systems") || roleLower.contains("distributed") || roleLower.contains("platform") || roleLower.contains("api"));
        boolean isFrontend = roleLower.contains("front") || roleLower.contains("react") || roleLower.contains("ui") || roleLower.contains("web") || roleLower.contains("mobile") || roleLower.contains("ios") || roleLower.contains("android");

        // Role-specific + optional session-unique randomization seed:
        // - When sessionSeed is null, order is deterministic (stable across repeat checks).
        // - When sessionSeed is provided (each generated baseline session), questions/options shuffle strictly within the role's bank.
        Random rng = sessionSeed != null ? new Random(sessionSeed) : null;

        // -------------------------------------------------------------
        // SECTION A: Conceptual Competencies (4 MCQs, ~10 min total)
        // -------------------------------------------------------------
        if (isDataAnalyst) {
            List<Map<String, Object>> bank = new ArrayList<>();
            bank.add(createMcqQuestion("da_q1", 1, "A", "Section A: Conceptual Competencies", "SQL Aggregation & Filtering",
                    "Which SQL clause filters grouped aggregate results AFTER GROUP BY executes?",
                    List.of("A. WHERE", "B. HAVING", "C. ORDER BY", "D. DISTINCT"),
                    "b", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("da_q2", 2, "A", "Section A: Conceptual Competencies", "SQL Window Functions",
                    "What is the difference between RANK() and DENSE_RANK() when two rows tie for first place?",
                    List.of("A. RANK() skips 2 and assigns 3 next; DENSE_RANK() assigns 2 next with no gaps",
                            "B. DENSE_RANK() skips values on ties; RANK() never skips",
                            "C. RANK() only works on numeric columns",
                            "D. They return identical output in every query"),
                    "a", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("da_q3", 3, "A", "Section A: Conceptual Competencies", "Statistical Analysis & Skew",
                    "When analyzing heavily right-skewed income or latency data containing extreme outliers, which measure best represents the typical observation?",
                    List.of("A. Arithmetic Mean", "B. Median (50th percentile)", "C. Variance", "D. Range"),
                    "b", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("da_q4", 4, "A", "Section A: Conceptual Competencies", "Experimentation & A/B Testing",
                    "In an A/B test, what does a p-value of 0.03 mean under standard statistical interpretation (alpha = 0.05)?",
                    List.of("A. There is a 97% chance the new feature increases revenue",
                            "B. Assuming the null hypothesis holds, observing a result at least this extreme has probability 3%",
                            "C. The sample size is guaranteed to be sufficient",
                            "D. The effect size is 3%"),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("da_q5", 5, "A", "Section A: Conceptual Competencies", "SQL Joins & NULL Handling",
                    "Which join preserves all rows from the left table and fills unmatched right-table columns with NULL?",
                    List.of("A. INNER JOIN", "B. LEFT JOIN", "C. CROSS JOIN", "D. SELF JOIN"),
                    "b", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            if (rng != null) Collections.shuffle(bank, rng);
            for (int i = 0; i < 4; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "diag_q" + (i + 1));
                q.put("questionNumber", i + 1);
                questions.add(q);
            }
        } else if (isDataEng) {
            List<Map<String, Object>> bank = new ArrayList<>();
            bank.add(createMcqQuestion("de_q1", 1, "A", "Section A: Conceptual Competencies", "Dimensional Data Modeling",
                    "In a Star Schema warehouse, what distinguishes a Fact table from a Dimension table?",
                    List.of("A. Fact tables store quantitative metrics and foreign keys; Dimension tables store descriptive attributes",
                            "B. Dimension tables store only timestamps",
                            "C. Fact tables are always denormalized text blobs",
                            "D. Dimension tables never have primary keys"),
                    "a", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("de_q2", 2, "A", "Section A: Conceptual Competencies", "ETL Pipeline Reliability",
                    "Why is idempotency essential in scheduled batch ETL pipelines?",
                    List.of("A. It eliminates the need for schemas",
                            "B. Re-running a failed or retried job produces the exact same target state without duplicating rows",
                            "C. It forces pipelines to run single-threaded",
                            "D. It prevents compression of Parquet files"),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("de_q3", 3, "A", "Section A: Conceptual Competencies", "Columnar Storage & Parquet",
                    "Why do analytical engines query columnar formats (like Apache Parquet) dramatically faster than row-oriented CSV for aggregations?",
                    List.of("A. Columnar files skip reading unrequested columns and compress homogeneous column values efficiently",
                            "B. Columnar files forbid WHERE predicates",
                            "C. CSV cannot represent integers",
                            "D. Parquet loads all rows into browser memory"),
                    "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("de_q4", 4, "A", "Section A: Conceptual Competencies", "Data Partitioning & Skew",
                    "In distributed Spark jobs, what causes severe straggler tasks during a join or groupBy?",
                    List.of("A. Even hash partitioning",
                            "B. Data skew where one partition key (e.g. NULL or hot customer ID) receives disproportionately more rows",
                            "C. Broadcast joins on small lookup tables",
                            "D. Column pruning"),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("de_q5", 5, "A", "Section A: Conceptual Competencies", "Slowly Changing Dimensions",
                    "How does Slowly Changing Dimension (SCD) Type 2 preserve historical attribute changes?",
                    List.of("A. Overwrites the existing row in place",
                            "B. Inserts a new versioned row with effective start/end timestamps or a current-flag",
                            "C. Drops older partitions automatically",
                            "D. Stores changes only in logs"),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            if (rng != null) Collections.shuffle(bank, rng);
            for (int i = 0; i < 4; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "diag_q" + (i + 1));
                q.put("questionNumber", i + 1);
                questions.add(q);
            }
        } else if (isDevops) {
            List<Map<String, Object>> bank = new ArrayList<>();
            bank.add(createMcqQuestion("ops_q1", 1, "A", "Section A: Conceptual Competencies", "Kubernetes Health Probes",
                    "What is the key operational difference between a Kubernetes liveness probe and a readiness probe?",
                    List.of("A. Failing readiness removes the pod from Service endpoints; failing liveness restarts the container",
                            "B. Failing liveness only pauses autoscaling",
                            "C. Readiness probes delete the Deployment",
                            "D. They execute the exact same action"),
                    "a", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("ops_q2", 2, "A", "Section A: Conceptual Competencies", "Containers & Image Layers",
                    "Why should dependencies (e.g. pom.xml / package.json) be copied and installed BEFORE copying application source code in a Dockerfile?",
                    List.of("A. Docker layer caching reuses the dependency layer when only source code changes, speeding up rebuilds",
                            "B. Docker cannot copy directories after RUN",
                            "C. It removes the need for a base image",
                            "D. It disables TLS inside containers"),
                    "a", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("ops_q3", 3, "A", "Section A: Conceptual Competencies", "SRE Reliability Metrics",
                    "If a service has an availability SLO of 99.9% over 30 days (~43,200 minutes), what is its approximate monthly error budget?",
                    List.of("A. ~4.3 minutes", "B. ~43.2 minutes", "C. ~4.3 hours", "D. ~24 hours"),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("ops_q4", 4, "A", "Section A: Conceptual Competencies", "Zero-Downtime Deployments",
                    "Which deployment strategy lets you route 5% of production traffic to a new release to detect errors before full rollout?",
                    List.of("A. Recreate deployment", "B. Canary deployment", "C. Cold backup restore", "D. Single-replica restart"),
                    "b", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("ops_q5", 5, "A", "Section A: Conceptual Competencies", "Infrastructure as Code",
                    "What is the primary purpose of remote state locking in Terraform?",
                    List.of("A. Encrypting container logs",
                            "B. Preventing concurrent applies from corrupting shared infrastructure state",
                            "C. Compressing YAML manifests",
                            "D. Caching DNS lookups"),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            if (rng != null) Collections.shuffle(bank, rng);
            for (int i = 0; i < 4; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "diag_q" + (i + 1));
                q.put("questionNumber", i + 1);
                questions.add(q);
            }
        } else if (isSecurity) {
            List<Map<String, Object>> bank = new ArrayList<>();
            bank.add(createMcqQuestion("sec_q1", 1, "A", "Section A: Conceptual Competencies", "Injection Prevention",
                    "Which defense reliably eliminates SQL Injection vulnerabilities at the data-access layer?",
                    List.of("A. Parameterized queries (prepared statements) separating SQL code from user data",
                            "B. Checking for the word SELECT in lowercase",
                            "C. Base64-encoding the input string",
                            "D. Client-side form validation only"),
                    "a", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("sec_q2", 2, "A", "Section A: Conceptual Competencies", "OAuth 2.1 & PKCE",
                    "What attack does PKCE (code_challenge / code_verifier with S256) prevent in the OAuth 2.0 Authorization Code flow?",
                    List.of("A. SQL injection", "B. Authorization code interception/injection attacks", "C. Buffer overflows", "D. DNS amplification"),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("sec_q3", 3, "A", "Section A: Conceptual Competencies", "Password Storage",
                    "Why must passwords be stored with slow salted KDFs (bcrypt/Argon2) rather than plain SHA-256?",
                    List.of("A. SHA-256 is too slow for login",
                            "B. Plain fast hashes are vulnerable to rainbow tables and high-speed GPU brute-forcing",
                            "C. bcrypt allows decrypting the original password",
                            "D. Argon2 hides the username column"),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("sec_q4", 4, "A", "Section A: Conceptual Competencies", "Web Security & XSS",
                    "Which combination most effectively prevents session theft via Reflected/Stored XSS?",
                    List.of("A. Context-aware output escaping, strict Content-Security-Policy, and HttpOnly session cookies",
                            "B. Disabling HTTPS",
                            "C. Storing tokens inside URL query parameters",
                            "D. Using wildcard Access-Control-Allow-Origin: *"),
                    "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            if (rng != null) Collections.shuffle(bank, rng);
            for (int i = 0; i < 4; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "diag_q" + (i + 1));
                q.put("questionNumber", i + 1);
                questions.add(q);
            }
        } else if (isQa) {
            List<Map<String, Object>> bank = new ArrayList<>();
            bank.add(createMcqQuestion("qa_q1", 1, "A", "Section A: Conceptual Competencies", "Test Pyramid Strategy",
                    "In a balanced automated testing pyramid, which layer should contain the largest number of fast, isolated tests?",
                    List.of("A. Unit tests", "B. Manual exploratory checks", "C. End-to-end browser tests", "D. Production smoke tests"),
                    "a", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("qa_q2", 2, "A", "Section A: Conceptual Competencies", "Boundary Value Analysis",
                    "A field accepts integers in [1, 100]. Which set best applies Boundary Value Analysis?",
                    List.of("A. 0, 1, 2, 99, 100, 101", "B. 25, 50, 75", "C. 10, 20, 30", "D. 50 only"),
                    "a", 2, "easy", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("qa_q3", 3, "A", "Section A: Conceptual Competencies", "Test Flakiness & Determinism",
                    "What is the most common cause of flaky end-to-end UI tests in CI pipelines?",
                    List.of("A. Fixed sleep() timers racing asynchronous network or rendering updates instead of explicit waits",
                            "B. Using descriptive test names",
                            "C. Running tests against an isolated test DB",
                            "D. Asserting HTTP status codes"),
                    "a", 2, "medium", isGeneralGuidance, guidanceClassification, company, role));
            bank.add(createMcqQuestion("qa_q4", 4, "A", "Section A: Conceptual Competencies", "API Contract Testing",
                    "When testing a REST DELETE endpoint for idempotency, what behavior confirms safe retries?",
                    List.of("A. Subsequent deletes fail with HTTP 500",
                            "B. Repeated requests leave the resource absent without unintended side effects or server errors",
                            "C. Every call creates a duplicate row",
                            "D. Authentication is bypassed on retry"),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role));
            if (rng != null) Collections.shuffle(bank, rng);
            for (int i = 0; i < 4; i++) {
                Map<String, Object> q = new LinkedHashMap<>(bank.get(i));
                q.put("id", "diag_q" + (i + 1));
                q.put("questionNumber", i + 1);
                questions.add(q);
            }
        } else if (isAi) {
            questions.add(createMcqQuestion(
                    "diag_q1", 1, "A", "Section A: Conceptual Competencies",
                    "Machine Learning & Optimization",
                    "Why does feature normalization (e.g., standardizing continuous variables to zero mean and unit variance) accelerate gradient descent convergence?",
                    List.of(
                            "A. It eliminates all local minima in non-convex loss surfaces",
                            "B. It makes loss surface contours more spherical, dampening oscillations and permitting higher learning rates",
                            "C. It guarantees global convergence in exactly one training epoch",
                            "D. It removes the necessity of backpropagation"
                    ),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q2", 2, "A", "Section A: Conceptual Competencies",
                    "Model Evaluation & Generalization",
                    "When evaluating a neural network exhibiting 99% training accuracy and 71% validation accuracy (overfitting / high variance), which technique directly penalizes large weights?",
                    List.of(
                            "A. Increasing the learning rate by 10x",
                            "B. L2 regularization (weight decay) adding the squared Euclidean norm of weights to the objective loss",
                            "C. Disabling all dropout layers",
                            "D. Reducing the training dataset size"
                    ),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q3", 3, "A", "Section A: Conceptual Competencies",
                    "Deep Learning & Transformer Architectures",
                    "What is the theoretical time and memory complexity of standard scaled dot-product self-attention with respect to sequence length N (embedding dimension D)?",
                    List.of(
                            "A. O(N) linear time and O(1) memory",
                            "B. O(N^2 * D) time and O(N^2) memory for the pairwise attention matrix",
                            "C. O(N log N) time and O(D) memory",
                            "D. O(D^2) time independent of sequence length N"
                    ),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            if (isMicrosoft) {
                questions.add(createMcqQuestion(
                        "diag_q4", 4, "A", "Section A: Conceptual Competencies",
                        "Engineering Fundamentals & Tensor Memory Layout",
                        "In a packed row-major DirectML tensor, what does a width stride of 1 mean?",
                        List.of(
                                "A. Each element along the width dimension occupies exactly 1 byte in memory",
                                "B. Consecutive elements along the width dimension occupy adjacent positions in linear memory",
                                "C. The tensor dimension has a fixed size of only 1 column across all rows",
                                "D. Adjacent rows are stored contiguously in memory with no offset between them"
                        ),
                        "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role,
                        "Source-informed technical practice",
                        "Source-informed technical practice grounded in DirectML tensor strides and memory layout documentation (learn.microsoft.com/en-us/windows/ai/directml/dml-strides). Practice question, not an official Microsoft interview question."
                ));
            } else {
                questions.add(createMcqQuestion(
                        "diag_q4", 4, "A", "Section A: Conceptual Competencies",
                        "ML System Design & Evaluation Metrics",
                        "In a production diagnostic classification system where false negatives (missing a condition) have severe consequences, which metric should guide the classification threshold?",
                        List.of(
                                "A. Recall (Sensitivity) = True Positives / (True Positives + False Negatives)",
                                "B. Precision = True Positives / (True Positives + False Positives) alone",
                                "C. Accuracy alone without class balance adjustment",
                                "D. Raw cross-entropy loss without calibration"
                        ),
                        "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role,
                        "General role guidance",
                        "Foundational evaluation metric in machine learning systems. General role guidance."
                ));
            }
        } else if (isBackend) {
            questions.add(createMcqQuestion(
                    "diag_q1", 1, "A", "Section A: Conceptual Competencies",
                    "Distributed Systems & Caching",
                    "In a distributed microservice architecture under high read concurrency, how does the Cache-Aside pattern mitigate cache stampede upon hot key expiration?",
                    List.of(
                            "A. Using probabilistic early expiration (XFetch) or distributed mutex locks around the database fetch",
                            "B. Setting TTL to zero so all reads bypass the cache",
                            "C. Writing all queries synchronously to disk before returning to client",
                            "D. Replacing Redis with an unindexed relational view"
                    ),
                    "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q2", 2, "A", "Section A: Conceptual Competencies",
                    "DBMS & Transaction Isolation",
                    "In relational database engines, what anomaly is strictly prevented under Repeatable Read isolation that is allowed under Read Committed?",
                    List.of(
                            "A. Dirty Read only",
                            "B. Non-repeatable (fuzzy) read where re-reading a row in the same transaction sees modified committed values",
                            "C. Write skew in distributed two-phase commits",
                            "D. Cascading rollbacks in unlogged tables"
                    ),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q3", 3, "A", "Section A: Conceptual Competencies",
                    "Microservices & Reliability",
                    "When designing a distributed service receiving at-least-once message deliveries, what mechanism guarantees idempotent execution?",
                    List.of(
                            "A. Storing unique idempotency keys in a transactional store or Redis with conditional inserts (INSERT ON CONFLICT / SETNX)",
                            "B. Switching message broker transport to UDP",
                            "C. Removing message acknowledgments",
                            "D. Generating a new random transaction ID on every retry"
                    ),
                    "a", 2, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q4", 4, "A", "Section A: Conceptual Competencies",
                    "Database Indexing & Query Plans",
                    "Why are B+ Trees preferred over Hash indexes as primary table storage indexes in relational engines (e.g. InnoDB clustered index)?",
                    List.of(
                            "A. B+ Trees support efficient range scans (BETWEEN, <, >) via linked leaf pages, whereas Hash tables only support exact key lookups",
                            "B. Hash tables require O(N^2) space for every record",
                            "C. B+ Trees have O(1) worst-case lookup time whereas Hash tables are always O(N)",
                            "D. Hash tables cannot store numerical values"
                    ),
                    "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
        } else if (isFrontend) {
            questions.add(createMcqQuestion(
                    "diag_q1", 1, "A", "Section A: Conceptual Competencies",
                    "JavaScript Engine & Concurrency",
                    "In the browser JavaScript event loop, which queue has strict priority and drains completely before the next macrotask (e.g. setTimeout) executes?",
                    List.of(
                            "A. Microtask queue (Promises, queueMicrotask, MutationObserver)",
                            "B. RequestAnimationFrame callback queue",
                            "C. DOM I/O event listener queue",
                            "D. Web Worker background message queue"
                    ),
                    "a", 2, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q2", 2, "A", "Section A: Conceptual Competencies",
                    "React Virtual DOM & Reconciliation",
                    "Why should array indices NOT be used as keys when rendering dynamic lists in React where items can be reordered, inserted, or removed?",
                    List.of(
                            "A. It causes React to crash immediately with an unrecoverable runtime exception",
                            "B. It confuses component state pairing across re-renders, causing uncontrolled inputs and animation states to attach to the wrong DOM nodes",
                            "C. React ignores keys completely if they are numeric",
                            "D. It increases bundle size by duplicating virtual DOM nodes"
                    ),
                    "b", 2, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q3", 3, "A", "Section A: Conceptual Competencies",
                    "Web Performance & Core Web Vitals",
                    "Which Core Web Vital metric measures visual stability by calculating the sum total of all unexpected layout shifts occurring throughout page lifespan?",
                    List.of(
                            "A. Cumulative Layout Shift (CLS)",
                            "B. Largest Contentful Paint (LCP)",
                            "C. Interaction to Next Paint (INP)",
                            "D. First Contentful Paint (FCP)"
                    ),
                    "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q4", 4, "A", "Section A: Conceptual Competencies",
                    "Browser Rendering Architecture",
                    "Modifying which CSS properties triggers ONLY compositing without triggering expensive Layout (reflow) or Paint stages in modern GPU-accelerated browsers?",
                    List.of(
                            "A. width and height",
                            "B. transform and opacity",
                            "C. top and left",
                            "D. margin and padding"
                    ),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
        } else {
            questions.add(createMcqQuestion(
                    "diag_q1", 1, "A", "Section A: Conceptual Competencies",
                    "Arrays & Algorithmic Invariants",
                    "You are given a sorted integer array and must find two numbers that sum to a target. What is the tightest time and space complexity possible?",
                    List.of(
                            "A. O(N log N) time and O(N) space via sorting and hashing",
                            "B. O(N) time and O(1) auxiliary space using two converging pointers",
                            "C. O(N^2) time and O(1) space with nested loops",
                            "D. O(log N) time and O(N) space via segment trees"
                    ),
                    "b", 2, "easy", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q2", 2, "A", "Section A: Conceptual Competencies",
                    "Dynamic Programming",
                    "In the 0/1 Knapsack problem with N items and maximum capacity W, what state recurrence allows reducing auxiliary space from O(N*W) to O(W)?",
                    List.of(
                            "A. Iterate capacity W backwards (from W down to weight[i]) using a 1D DP array",
                            "B. Iterate capacity W forward (from 0 up to W) using a 1D DP array",
                            "C. Greedily pick the highest value-to-weight ratio item without memoization",
                            "D. Sort items by weight in O(N log N) and use binary search"
                    ),
                    "a", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            questions.add(createMcqQuestion(
                    "diag_q3", 3, "A", "Section A: Conceptual Competencies",
                    "Trees & Graphs",
                    "When detecting cycles in a directed graph using Depth-First Search (DFS), what node coloring or state indicates a back-edge (cycle)?",
                    List.of(
                            "A. Encountering an unvisited node (WHITE)",
                            "B. Encountering a node currently on the active recursion stack (GRAY / In-Progress)",
                            "C. Encountering a node whose subtree is completely processed (BLACK / Visited)",
                            "D. Calculating tree diameter with double BFS"
                    ),
                    "b", 3, "medium", isGeneralGuidance, guidanceClassification, company, role
            ));
            if (isMicrosoft) {
                questions.add(createMcqQuestion(
                        "diag_q4", 4, "A", "Section A: Conceptual Competencies",
                        "Technical Problem Solving & Edge Case Invariants",
                        "According to Microsoft's official technical interview guidance, which practice is essential before writing implementation code for an algorithmic problem?",
                        List.of(
                                "A. Immediately begin writing code to maximize lines completed in the virtual editor",
                                "B. Clarify constraints/assumptions, validate boundary conditions (null/empty/overflow), and dry-run with edge cases before typing",
                                "C. Declare all helper variables as global static singletons",
                                "D. Default to brute-force O(N^2) without discussing trade-offs"
                        ),
                        "b", 2, "easy", isGeneralGuidance, guidanceClassification, company, role,
                        "Official employer interview guidance",
                        "Aligned with official Microsoft interview guidance (careers.microsoft.com). Practice question testing rubric-documented interview practices."
                ));
            } else {
                questions.add(createMcqQuestion(
                        "diag_q4", 4, "A", "Section A: Conceptual Competencies",
                        "Operating Systems & Concurrency",
                        "Which of the following is NOT one of Coffman's four necessary conditions for a deadlock to occur?",
                        List.of(
                                "A. Mutual Exclusion",
                                "B. Hold and Wait",
                                "C. Preemption allowed by kernel priority scheduler",
                                "D. Circular Wait"
                        ),
                        "c", 2, "easy", isGeneralGuidance, guidanceClassification, company, role,
                        "General role guidance",
                        "General operating systems concept. Not verified against company-specific hiring criteria."
                ));
            }
        }

        // -------------------------------------------------------------
        // SECTION B: Algorithmic Implementation (DSA Coding, 1 problem, ~10 min)
        // -------------------------------------------------------------
        int codingLcId;
        String codingTopic;
        String codingPrompt;
        if (isDataAnalyst) {
            codingLcId = 175; // Combine Two Tables (SQL)
            codingTopic = "SQL Joins & Reporting";
            codingPrompt = "Report the firstName, lastName, city, and state of each person in the Person table using a LEFT JOIN with Address so unmatched people are still returned with NULL city/state.";
        } else if (isDataEng) {
            codingLcId = 176; // Second Highest Salary (SQL)
            codingTopic = "SQL Subqueries & NULL Safety";
            codingPrompt = "Write a solution to find the second highest distinct salary from the Employee table. If there is no second highest salary, return null.";
        } else if (isDevops) {
            codingLcId = 56; // Merge Intervals
            codingTopic = "Intervals & Log Window Aggregation";
            codingPrompt = "Given an array of outage/deployment time intervals [start_i, end_i], merge all overlapping intervals and return non-overlapping windows in O(N log N) time.";
        } else if (isSecurity) {
            codingLcId = 20; // Valid Parentheses
            codingTopic = "Input Validation & Stack Parsing";
            codingPrompt = "Validate nested delimiter strings containing '(', ')', '{', '}', '[' and ']' strictly in O(N) time and O(N) space without unsafe recursion or regex backtracking.";
        } else if (isQa) {
            codingLcId = 217; // Contains Duplicate
            codingTopic = "Data Deduplication & Edge Cases";
            codingPrompt = "Given an integer array nums, return true if any value appears at least twice and false if every element is distinct. Handle empty/single-element edge cases cleanly in O(N) time.";
        } else if (isAi) {
            if (isMicrosoft) {
                codingLcId = 48; // Rotate Image
                codingTopic = "Matrix & In-Place Transformation";
                codingPrompt = "You are given an n x n 2D matrix representing an image, rotate the image by 90 degrees (clockwise). You have to rotate the image in-place, which means you have to modify the input 2D matrix directly. DO NOT allocate another 2D matrix and do the rotation. Optimize for O(N^2) time and O(1) auxiliary space.";
            } else {
                codingLcId = 74; // Search a 2D Matrix
                codingTopic = "Matrix & Binary Search";
                codingPrompt = "Write an efficient algorithm that searches for a value target in an m x n integer matrix. Integers in each row are sorted from left to right, and the first integer of each row is greater than the last integer of the previous row. Must achieve O(log(m * n)) time complexity.";
            }
        } else if (isBackend) {
            if (isMicrosoft) {
                codingLcId = 146; // LRU Cache
                codingTopic = "Design Structures & Hash Table";
                codingPrompt = "Design a data structure that follows the constraints of a Least Recently Used (LRU) cache. Implement the LRUCache class with get(key) and put(key, value) operations running in strictly O(1) average time complexity using a Hash Map and Doubly-Linked List.";
            } else {
                codingLcId = 56; // Merge Intervals
                codingTopic = "Intervals & Sorting";
                codingPrompt = "Given an array of intervals where intervals[i] = [start_i, end_i], merge all overlapping intervals, and return an array of the non-overlapping intervals that cover all intervals in the input. Optimize for O(N log N) time and O(N) space.";
            }
        } else if (isFrontend) {
            if (isMicrosoft) {
                codingLcId = 443; // String Compression
                codingTopic = "Two Pointers & In-Place String Mutation";
                codingPrompt = "Given an array of characters chars, compress it using the following algorithm: begin with an empty string s, and for each group of consecutive repeating characters in chars, append the character followed by the group's length. Must modify the input array in-place with O(1) extra space.";
            } else {
                codingLcId = 20; // Valid Parentheses
                codingTopic = "Stack & String Parsing";
                codingPrompt = "Given a string s containing just the characters '(', ')', '{', '}', '[' and ']', determine if the input string is valid. Open brackets must be closed by the same type of brackets in correct order, and every close bracket has a matching open bracket. Optimize for O(N) time and O(N) space.";
            }
        } else {
            if (isMicrosoft) {
                codingLcId = 56; // Merge Intervals
                codingTopic = "Intervals & Sorting";
                codingPrompt = "Given an array of intervals where intervals[i] = [start_i, end_i], merge all overlapping intervals, and return an array of the non-overlapping intervals that cover all intervals in the input. Optimize for O(N log N) time and O(N) space.";
            } else {
                codingLcId = 704; // Binary Search
                codingTopic = "Binary Search & Array Invariants";
                codingPrompt = "Given an array of integers nums which is sorted in ascending order, and an integer target, write a function to search target in nums. If target exists, return its index. Otherwise, return -1. You must write an algorithm with O(log n) runtime complexity.";
            }
        }

        Optional<LeetCodeCatalogService.CanonicalProblemMeta> metaOpt = leetCodeCatalogService.findByNumber(codingLcId);
        String probTitle = metaOpt.map(LeetCodeCatalogService.CanonicalProblemMeta::title).orElse("Problem #" + codingLcId);
        String probSlug = metaOpt.map(LeetCodeCatalogService.CanonicalProblemMeta::slug).orElse("problem-" + codingLcId);
        String probDiff = metaOpt.map(LeetCodeCatalogService.CanonicalProblemMeta::difficulty).orElse("Medium");
        String probUrl = metaOpt.map(LeetCodeCatalogService.CanonicalProblemMeta::url).orElse("https://leetcode.com/problems/" + probSlug + "/");

        Map<String, Object> codingQ = new LinkedHashMap<>();
        codingQ.put("id", "diag_q5");
        codingQ.put("section", "B");
        codingQ.put("sectionTitle", "Section B: Algorithmic Implementation");
        codingQ.put("questionNumber", 5);
        codingQ.put("type", "coding");
        codingQ.put("topic", codingTopic);
        codingQ.put("prompt", codingPrompt);
        codingQ.put("question", codingPrompt);
        codingQ.put("taskTitle", probTitle);
        codingQ.put("referenceLabel", "LeetCode #" + codingLcId);
        codingQ.put("referenceUrl", probUrl);
        codingQ.put("leetcodeId", codingLcId);
        codingQ.put("leetcodeNumber", codingLcId);
        codingQ.put("averageTimeMinutes", 10);
        codingQ.put("difficulty", probDiff.toLowerCase());
        codingQ.put("codingLabUrl", "/coding-lab?problem=" + codingLcId + "&url=" + URLEncoder.encode(probUrl, StandardCharsets.UTF_8) + "&title=" + URLEncoder.encode(probTitle, StandardCharsets.UTF_8));
        codingQ.put("isGeneralGuidance", isGeneralGuidance);
        codingQ.put("guidanceClassification", guidanceClassification);
        codingQ.put("companyName", company);
        codingQ.put("targetRole", role);

        String codingEvidenceType = isMicrosoft
                ? "Community-reported candidate problems"
                : (isGeneralGuidance ? "General role guidance" : "Source-informed technical practice");
        String codingProvenanceNote = isMicrosoft
                ? "Community-reported candidate practice problem from historical LeetCode community distributions. Not an official Microsoft interview question or employer endorsement."
                : (isGeneralGuidance ? "Standard canonical LeetCode problem selected for foundational algorithmic practice." : "Algorithmic practice problem aligned with role requirements.");
        codingQ.put("evidenceType", codingEvidenceType);
        codingQ.put("provenanceNote", codingProvenanceNote);

        questions.add(codingQ);

        // Shuffle MCQ options per session seed so repeated baseline attempts never memorize option letters
        if (rng != null) {
            for (Map<String, Object> q : questions) {
            if (!"mcq".equalsIgnoreCase(String.valueOf(q.get("type")))) continue;
            Object rawChoices = q.get("choices");
            String origCorrect = String.valueOf(q.get("correctAnswer")).trim().toLowerCase(Locale.ROOT);
            if (!(rawChoices instanceof List<?> list) || list.size() < 2) continue;
            List<Map<String, String>> copied = new ArrayList<>();
            String correctText = null;
            for (Object c : list) {
                if (c instanceof Map<?, ?> cm) {
                    String cid = String.valueOf(cm.get("id")).toLowerCase(Locale.ROOT);
                    String ctext = String.valueOf(cm.get("text"));
                    if (cid.equals(origCorrect)) correctText = ctext;
                    copied.add(new LinkedHashMap<>(Map.of("id", cid, "text", ctext)));
                }
            }
            if (correctText == null) continue;
            Collections.shuffle(copied, rng);
            String[] letters = {"a", "b", "c", "d", "e", "f"};
            List<Map<String, String>> newChoices = new ArrayList<>();
            List<String> newOptions = new ArrayList<>();
            String newCorrect = origCorrect;
            for (int i = 0; i < copied.size() && i < letters.length; i++) {
                String letter = letters[i];
                String label = letter.toUpperCase(Locale.ROOT);
                String text = copied.get(i).get("text");
                if (text.equals(correctText)) newCorrect = letter;
                newChoices.add(Map.of("id", letter, "label", label, "text", text));
                newOptions.add(label + ". " + text);
            }
                q.put("choices", newChoices);
                q.put("options", newOptions);
                q.put("correctAnswer", newCorrect);
            }
        }

        return questions;
    }

    private Map<String, Object> createMcqQuestion(
            String id, int number, String section, String sectionTitle,
            String topic, String prompt, List<String> options,
            String correctAnswer, int timeMinutes, String difficulty,
            boolean isGeneralGuidance, String guidanceClassification,
            String companyName, String targetRole,
            String evidenceType, String provenanceNote
    ) {
        List<Map<String, String>> choices = new ArrayList<>();
        for (String opt : options) {
            String label = opt.substring(0, 1);
            String idVal = label.toLowerCase();
            String text = opt.length() > 3 ? opt.substring(3).trim() : opt;
            choices.add(Map.of("id", idVal, "label", label, "text", text));
        }

        Map<String, Object> q = new LinkedHashMap<>();
        q.put("id", id);
        q.put("section", section);
        q.put("sectionTitle", sectionTitle);
        q.put("questionNumber", number);
        q.put("type", "mcq");
        q.put("topic", topic);
        q.put("prompt", prompt);
        q.put("question", prompt);
        q.put("options", options);
        q.put("choices", choices);
        q.put("correctAnswer", correctAnswer.toLowerCase());
        q.put("averageTimeMinutes", timeMinutes);
        q.put("difficulty", difficulty);
        q.put("isGeneralGuidance", isGeneralGuidance);
        q.put("guidanceClassification", guidanceClassification);
        q.put("companyName", companyName);
        q.put("targetRole", targetRole);
        q.put("evidenceType", evidenceType);
        q.put("provenanceNote", provenanceNote);
        return q;
    }

    private Map<String, Object> createMcqQuestion(
            String id, int number, String section, String sectionTitle,
            String topic, String prompt, List<String> options,
            String correctAnswer, int timeMinutes, String difficulty,
            boolean isGeneralGuidance, String guidanceClassification,
            String companyName, String targetRole
    ) {
        String defaultType = isGeneralGuidance ? "General role guidance" : "Source-informed technical practice";
        String defaultNote = isGeneralGuidance
                ? "General industry role guidance. Not verified against company-specific hiring criteria."
                : "Source-informed technical practice aligned with role requirements based on public technical sources.";
        return createMcqQuestion(id, number, section, sectionTitle, topic, prompt, options, correctAnswer, timeMinutes, difficulty, isGeneralGuidance, guidanceClassification, companyName, targetRole, defaultType, defaultNote);
    }
}
