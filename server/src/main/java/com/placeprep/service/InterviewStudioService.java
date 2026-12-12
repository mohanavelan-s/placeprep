package com.placeprep.service;

import com.placeprep.exception.AppException;
import com.placeprep.model.User;
import com.placeprep.util.JsonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class InterviewStudioService {

    private static final Set<String> ALLOWED_MODES = Set.of(
            "technical", "hr", "coding", "sql", "project", "behavioral"
    );

    private record InterviewPrompt(String skillKey, String prompt, List<String> expectedConcepts) {}

    private final JdbcTemplate jdbcTemplate;
    private final AiService aiService;
    private final IntelligenceService intelligenceService;

    @Autowired
    public InterviewStudioService(
            JdbcTemplate jdbcTemplate,
            @Lazy AiService aiService,
            @Lazy IntelligenceService intelligenceService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.aiService = aiService;
        this.intelligenceService = intelligenceService;
    }

    public Map<String, Object> getStudioOverview(User user) {
        List<Map<String, Object>> sessions = listSessions(user, 15);
        List<Map<String, Object>> completed = sessions.stream()
                .filter(s -> "completed".equalsIgnoreCase(String.valueOf(s.get("status"))))
                .toList();

        Double avgOverall = completed.isEmpty() ? null :
                Math.round(completed.stream()
                        .mapToDouble(s -> s.get("overallScore") instanceof Number n ? n.doubleValue() : 0.0)
                        .average().orElse(0.0) * 10.0) / 10.0;

        Set<String> recurringWeaknesses = new LinkedHashSet<>();
        for (Map<String, Object> s : completed) {
            if (s.get("recurringWeaknesses") instanceof List<?> list) {
                for (Object item : list) {
                    if (item != null) recurringWeaknesses.add(String.valueOf(item));
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessions", sessions);
        out.put("completedCount", completed.size());
        out.put("averageScore", avgOverall);
        out.put("recurringWeaknesses", new ArrayList<>(recurringWeaknesses));
        out.put("modes", List.of("technical", "coding", "sql", "project", "behavioral", "hr"));
        out.put("speechDisclaimer", "Speech pacing and word-count metrics are observable delivery indicators only; PlacePrep never infers personality or actual emotional confidence from speech.");
        return out;
    }

    public Map<String, Object> startSession(User user, Map<String, Object> req) {
        String mode = req != null ? String.valueOf(req.getOrDefault("mode", "technical")).trim().toLowerCase() : "technical";
        if (!ALLOWED_MODES.contains(mode)) {
            throw new AppException("Unsupported interview mode: " + mode, HttpStatus.BAD_REQUEST);
        }
        String targetRole = trimOrDefault(req != null ? req.get("targetRole") : null,
                user.getTargetRole() != null ? user.getTargetRole() : "Software Development Engineer");
        String companyName = trimOrDefault(req != null ? req.get("companyName") : null, "Standard Tech");
        String focusTopic = trimOrDefault(req != null ? req.get("focusTopic") : null, resolveDefaultFocus(user, mode));

        UUID sessionId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO interview_sessions (id, user_id, mode, target_role, company_name, focus_topic, status, current_question_index, started_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'active', 0, NOW())",
                sessionId, user.getId(), mode, targetRole, companyName, focusTopic
        );

        InterviewPrompt opening = buildPrompt(mode, targetRole, companyName, focusTopic, 0, null);
        insertTurn(sessionId, user.getId(), 0, "primary", opening.skillKey(), opening.prompt(), opening.expectedConcepts());

        return getSessionDetail(user, sessionId);
    }

    public Map<String, Object> submitResponse(User user, UUID sessionId, Map<String, Object> req) {
        Map<String, Object> detail = getSessionDetail(user, sessionId);
        if (!"active".equalsIgnoreCase(String.valueOf(detail.get("status")))) {
            throw new AppException("This interview session has already ended.", HttpStatus.BAD_REQUEST);
        }

        String answer = req != null ? String.valueOf(req.getOrDefault("answer", "")).trim() : "";
        if (answer.length() < 8) {
            throw new AppException("Provide a clear verbal or written response (min 8 characters).", HttpStatus.BAD_REQUEST);
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> turns = (List<Map<String, Object>>) detail.get("turns");
        Map<String, Object> activeTurn = turns.stream()
                .filter(t -> t.get("userAnswer") == null)
                .findFirst()
                .orElseThrow(() -> new AppException("No pending prompt in this session.", HttpStatus.BAD_REQUEST));

        UUID turnId = UUID.fromString(String.valueOf(activeTurn.get("id")));
        int turnIndex = ((Number) activeTurn.get("turnIndex")).intValue();
        String skillKey = String.valueOf(activeTurn.getOrDefault("skillKey", "comm_clarity"));
        String promptText = String.valueOf(activeTurn.get("prompt"));
        @SuppressWarnings("unchecked")
        List<String> expected = (List<String>) activeTurn.getOrDefault("expectedConcepts", List.of());

        Map<String, Object> speechMetrics = sanitizeSpeechMetrics(
                req.get("speechMetrics") instanceof Map<?, ?> m ? m : null,
                answer
        );

        Map<String, Object> eval = evaluateAnswer(
                String.valueOf(detail.get("mode")),
                promptText,
                expected,
                answer,
                speechMetrics
        );

        double turnScore = ((Number) eval.get("score")).doubleValue();

        jdbcTemplate.update(
                "UPDATE interview_turns SET user_answer = ?, speech_metrics = ?::jsonb, evaluation = ?::jsonb, score = ?, answered_at = NOW() WHERE id = ? AND user_id = ?",
                answer,
                JsonUtil.toJson(speechMetrics),
                JsonUtil.toJson(eval),
                turnScore,
                turnId,
                user.getId()
        );

        if (intelligenceService != null) {
            String domain = switch (String.valueOf(detail.get("mode"))) {
                case "sql" -> "sql_dbms";
                case "coding" -> "dsa";
                case "project" -> "projects";
                case "hr", "behavioral" -> "communication";
                default -> "interview";
            };
            String mistake = turnScore < 65.0 ? String.valueOf(eval.getOrDefault("gapSummary", "Needs deeper explanation")) : null;
            intelligenceService.recordEvidence(
                    user.getId(),
                    skillKey,
                    domain,
                    "interview",
                    sessionId,
                    turnScore >= 65.0,
                    turnScore,
                    "medium",
                    speechMetrics.get("durationSeconds") instanceof Number n ? n.intValue() : 120,
                    mistake,
                    String.valueOf(eval.getOrDefault("feedback", ""))
            );
        }

        boolean finishNow = Boolean.TRUE.equals(req.get("finishSession")) || turnIndex >= 3;
        if (finishNow) {
            finalizeSessionInternal(user, sessionId);
        } else {
            int nextIndex = turnIndex + 1;
            boolean askFollowUp = Boolean.TRUE.equals(eval.get("followUpNeeded")) && turnIndex % 2 == 0;
            InterviewPrompt nextPrompt = buildPrompt(
                    String.valueOf(detail.get("mode")),
                    String.valueOf(detail.get("targetRole")),
                    String.valueOf(detail.get("companyName")),
                    String.valueOf(detail.get("focusTopic")),
                    nextIndex,
                    askFollowUp ? String.valueOf(eval.getOrDefault("followUpQuestion", "")) : null
            );
            insertTurn(sessionId, user.getId(), nextIndex, askFollowUp ? "followup" : "primary",
                    nextPrompt.skillKey(), nextPrompt.prompt(), nextPrompt.expectedConcepts());
            jdbcTemplate.update(
                    "UPDATE interview_sessions SET current_question_index = ? WHERE id = ? AND user_id = ?",
                    nextIndex, sessionId, user.getId()
            );
        }

        return getSessionDetail(user, sessionId);
    }

    public Map<String, Object> completeSession(User user, UUID sessionId) {
        getSessionDetail(user, sessionId);
        finalizeSessionInternal(user, sessionId);
        return getSessionDetail(user, sessionId);
    }

    public Map<String, Object> deleteSession(User user, UUID sessionId) {
        int deleted = jdbcTemplate.update("DELETE FROM interview_sessions WHERE id = ? AND user_id = ?", sessionId, user.getId());
        if (deleted == 0) {
            throw new AppException("Interview session not found.", HttpStatus.NOT_FOUND);
        }
        return Map.of("success", true, "deleted", deleted);
    }

    public Map<String, Object> getSessionDetail(User user, UUID sessionId) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT * FROM interview_sessions WHERE id = ? AND user_id = ?",
                (rs, rowNum) -> mapSessionRow(rs),
                sessionId, user.getId()
        );
        if (rows.isEmpty()) {
            throw new AppException("Interview session not found.", HttpStatus.NOT_FOUND);
        }
        Map<String, Object> session = new LinkedHashMap<>(rows.get(0));
        List<Map<String, Object>> turns = jdbcTemplate.query(
                "SELECT * FROM interview_turns WHERE session_id = ? AND user_id = ? ORDER BY turn_index ASC",
                (rs, rowNum) -> {
                    Map<String, Object> t = new LinkedHashMap<>();
                    t.put("id", rs.getObject("id", UUID.class).toString());
                    t.put("sessionId", rs.getObject("session_id", UUID.class).toString());
                    t.put("turnIndex", rs.getInt("turn_index"));
                    t.put("questionType", rs.getString("question_type"));
                    t.put("skillKey", rs.getString("skill_key"));
                    t.put("prompt", rs.getString("prompt"));
                    List<String> expected = new ArrayList<>();
                    Array arr = rs.getArray("expected_concepts");
                    if (arr != null && arr.getArray() instanceof String[] s) expected.addAll(Arrays.asList(s));
                    t.put("expectedConcepts", expected);
                    t.put("userAnswer", rs.getString("user_answer"));
                    String smJson = rs.getString("speech_metrics");
                    t.put("speechMetrics", smJson != null ? JsonUtil.toMap(smJson) : null);
                    String evJson = rs.getString("evaluation");
                    t.put("evaluation", evJson != null ? JsonUtil.toMap(evJson) : null);
                    t.put("score", rs.getObject("score"));
                    Timestamp ans = rs.getTimestamp("answered_at");
                    t.put("answeredAt", ans != null ? ans.toInstant().atOffset(ZoneOffset.UTC).toString() : null);
                    return t;
                },
                sessionId, user.getId()
        );
        session.put("turns", turns);
        return session;
    }

    private void finalizeSessionInternal(User user, UUID sessionId) {
        List<Map<String, Object>> answeredTurns = jdbcTemplate.query(
                "SELECT evaluation, score FROM interview_turns WHERE session_id = ? AND user_id = ? AND user_answer IS NOT NULL",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("evaluation", JsonUtil.toMap(rs.getString("evaluation")));
                    m.put("score", rs.getObject("score"));
                    return m;
                },
                sessionId, user.getId()
        );

        if (answeredTurns.isEmpty()) {
            jdbcTemplate.update(
                    "UPDATE interview_sessions SET status = 'completed', overall_score = 0, completed_at = NOW() WHERE id = ? AND user_id = ?",
                    sessionId, user.getId()
            );
            return;
        }

        double sumTech = 0, sumClarity = 0, sumStruct = 0, sumComm = 0, sumApproach = 0, sumOverall = 0;
        Set<String> weaknesses = new LinkedHashSet<>();
        Set<String> feedback = new LinkedHashSet<>();

        for (Map<String, Object> t : answeredTurns) {
            @SuppressWarnings("unchecked")
            Map<String, Object> ev = (Map<String, Object>) t.get("evaluation");
            double s = t.get("score") instanceof Number n ? n.doubleValue() : 0.0;
            sumOverall += s;
            sumTech += metric(ev, "technicalCorrectness", s);
            sumClarity += metric(ev, "explanationClarity", s);
            sumStruct += metric(ev, "logicalStructure", s);
            sumComm += metric(ev, "communication", s);
            sumApproach += metric(ev, "problemSolving", s);
            if (ev.get("gapSummary") != null && !String.valueOf(ev.get("gapSummary")).isBlank()) {
                weaknesses.add(String.valueOf(ev.get("gapSummary")));
            }
            if (ev.get("feedback") != null && !String.valueOf(ev.get("feedback")).isBlank()) {
                feedback.add(String.valueOf(ev.get("feedback")));
            }
        }

        double n = answeredTurns.size();
        jdbcTemplate.update(
                "UPDATE interview_sessions SET status = 'completed', overall_score = ?, technical_score = ?, clarity_score = ?, " +
                        "structure_score = ?, communication_score = ?, approach_score = ?, recurring_weaknesses = ?::jsonb, actionable_feedback = ?::jsonb, completed_at = NOW() " +
                        "WHERE id = ? AND user_id = ?",
                round1(sumOverall / n),
                round1(sumTech / n),
                round1(sumClarity / n),
                round1(sumStruct / n),
                round1(sumComm / n),
                round1(sumApproach / n),
                JsonUtil.toJson(new ArrayList<>(weaknesses)),
                JsonUtil.toJson(new ArrayList<>(feedback)),
                sessionId,
                user.getId()
        );
    }

    private Map<String, Object> sanitizeSpeechMetrics(Map<?, ?> raw, String answer) {
        int wordCount = answer.isBlank() ? 0 : answer.trim().split("\\s+").length;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("wordCount", wordCount);
        m.put("measuredViaVoice", false);
        m.put("disclaimer", "Observable delivery counts only; does not measure internal confidence or personality.");
        if (raw != null) {
            if (raw.get("durationSeconds") instanceof Number dur && dur.intValue() > 0) {
                int sec = dur.intValue();
                m.put("durationSeconds", sec);
                m.put("wordsPerMinute", Math.round((wordCount * 60.0) / sec));
                m.put("measuredViaVoice", Boolean.TRUE.equals(raw.get("measuredViaVoice")));
            }
            if (raw.get("fillerCount") instanceof Number fc) {
                m.put("fillerCount", Math.max(0, fc.intValue()));
            }
        }
        return m;
    }

    private Map<String, Object> evaluateAnswer(
            String mode,
            String prompt,
            List<String> expected,
            String answer,
            Map<String, Object> speechMetrics
    ) {
        String lower = answer.toLowerCase();
        int matched = 0;
        List<String> missed = new ArrayList<>();
        for (String concept : expected) {
            String[] words = concept.toLowerCase().split("[\\s/,]+");
            boolean hit = Arrays.stream(words).anyMatch(w -> w.length() >= 3 && lower.contains(w));
            if (hit) matched++;
            else missed.add(concept);
        }

        int wordCount = ((Number) speechMetrics.getOrDefault("wordCount", 0)).intValue();
        double expectedRatio = expected.isEmpty() ? 0.6 : (matched / (double) expected.size());
        double technicalScore = round1(Math.min(98.0, 35.0 + expectedRatio * 58.0));
        double clarityScore = round1(Math.min(95.0, wordCount >= 40 ? 78.0 : wordCount >= 18 ? 64.0 : 45.0));
        double structureScore = round1((lower.contains("first") || lower.contains("then") || lower.contains("complexity") || lower.contains("result") || lower.contains("because")) ? 80.0 : 58.0);
        double communicationScore = round1((clarityScore + structureScore) / 2.0);
        double approachScore = round1(Math.min(95.0, (technicalScore * 0.6 + structureScore * 0.4)));
        double overall = round1(technicalScore * 0.35 + clarityScore * 0.2 + structureScore * 0.15 + communicationScore * 0.15 + approachScore * 0.15);

        String gapSummary = missed.isEmpty()
                ? (wordCount < 25 ? "Expand concrete technical depth and trade-offs." : "")
                : "Missed explaining: " + String.join(", ", missed.subList(0, Math.min(2, missed.size())));
        String feedback = missed.isEmpty()
                ? "Clear explanation covering core concepts. Add concrete complexity or boundary numbers to sharpen impact."
                : "Cover " + String.join(", ", missed.subList(0, Math.min(2, missed.size()))) + " explicitly next time.";
        String followUp = !missed.isEmpty()
                ? "Let's probe deeper: how does " + missed.get(0) + " affect edge cases or performance here?"
                : "What happens if input size scales 100x or concurrent writes happen?";

        if (aiService != null) {
            try {
                String llmPrompt = "Evaluate this " + mode + " mock interview answer.\nQuestion: " + prompt +
                        "\nExpected concepts: " + expected + "\nCandidate answer: " + answer +
                        "\nImportant: Do NOT claim to infer personality or true psychological confidence from text/speech." +
                        "\nReturn JSON only: {\"technicalCorrectness\":0-100,\"explanationClarity\":0-100,\"logicalStructure\":0-100,\"communication\":0-100,\"problemSolving\":0-100,\"feedback\":\"...\",\"gapSummary\":\"...\",\"followUpQuestion\":\"...\",\"followUpNeeded\":true/false}";
                String raw = aiService.completePrompt("You are a rigorous technical interviewer returning compact JSON.", llmPrompt);
                if (raw != null && raw.contains("{")) {
                    int s = raw.indexOf("{");
                    int e = raw.lastIndexOf("}");
                    if (e > s) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> parsed = JsonUtil.fromJson(raw.substring(s, e + 1), Map.class);
                        if (parsed != null && parsed.get("feedback") != null) {
                            technicalScore = metric(parsed, "technicalCorrectness", technicalScore);
                            clarityScore = metric(parsed, "explanationClarity", clarityScore);
                            structureScore = metric(parsed, "logicalStructure", structureScore);
                            communicationScore = metric(parsed, "communication", communicationScore);
                            approachScore = metric(parsed, "problemSolving", approachScore);
                            overall = round1(technicalScore * 0.35 + clarityScore * 0.2 + structureScore * 0.15 + communicationScore * 0.15 + approachScore * 0.15);
                            feedback = String.valueOf(parsed.get("feedback"));
                            if (parsed.get("gapSummary") != null) gapSummary = String.valueOf(parsed.get("gapSummary"));
                            if (parsed.get("followUpQuestion") != null) followUp = String.valueOf(parsed.get("followUpQuestion"));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        Map<String, Object> eval = new LinkedHashMap<>();
        eval.put("technicalCorrectness", technicalScore);
        eval.put("explanationClarity", clarityScore);
        eval.put("logicalStructure", structureScore);
        eval.put("communication", communicationScore);
        eval.put("problemSolving", approachScore);
        eval.put("score", overall);
        eval.put("feedback", feedback);
        eval.put("gapSummary", gapSummary);
        eval.put("followUpQuestion", followUp);
        eval.put("followUpNeeded", overall < 84.0 || !missed.isEmpty());
        return eval;
    }

    private InterviewPrompt buildPrompt(String mode, String role, String company, String focus, int turnIndex, String followUp) {
        if (followUp != null && !followUp.isBlank()) {
            return new InterviewPrompt(intelligenceService != null ? intelligenceService.inferSkill(focus, mode).key() : "interview_problem_solving",
                    followUp, List.of("edge cases", "complexity", "trade-offs"));
        }
        return switch (mode) {
            case "coding" -> switch (turnIndex) {
                case 0 -> new InterviewPrompt("arrays_hashing", "Coding (" + company + " - " + role + "): Walk through how you would optimize detecting subarrays or pairs matching a target in " + focus + ". Explain data structure invariants, complexity, and edge cases.", List.of("hash map", "O(n)", "edge cases", "space complexity"));
                case 2 -> new InterviewPrompt("binary_search", "Now explain how monotonic invariants let you reduce an optimization search from O(N^2) to O(N log N).", List.of("monotonic", "mid", "invariant", "O(log N)"));
                default -> new InterviewPrompt("trees_bst", "How do you decide between DFS recursion and iterative BFS when traversing hierarchical or cyclic structures?", List.of("stack", "queue", "visited", "complexity"));
            };
            case "sql" -> switch (turnIndex) {
                case 0 -> new InterviewPrompt("sql_joins", "SQL Round (" + role + "): Explain the difference between LEFT JOIN with a filter in ON vs WHERE, and how NULLs behave.", List.of("left join", "null", "filter", "cardinality"));
                case 2 -> new InterviewPrompt("sql_window_cte", "How would you find the top 2 salaries per department while preserving ties? Compare DENSE_RANK vs ROW_NUMBER.", List.of("dense_rank", "partition by", "cte", "ties"));
                default -> new InterviewPrompt("dbms_indexing_acid", "Why can adding B-Tree indexes speed up SELECT queries while slowing down INSERT/UPDATE throughput?", List.of("b-tree", "write overhead", "selectivity", "index"));
            };
            case "project" -> switch (turnIndex) {
                case 0 -> new InterviewPrompt("project_depth", "Project Defense (" + company + "): Walk through the architecture of your strongest project (" + focus + "). Why did you pick its database and API design?", List.of("architecture", "database", "trade-off", "bottleneck"));
                default -> new InterviewPrompt("cs_system_design", "If traffic spikes 10x or a third-party dependency times out, what breaks first in your project and how would you isolate it?", List.of("timeout", "retry", "cache", "bottleneck"));
            };
            case "hr", "behavioral" -> switch (turnIndex) {
                case 0 -> new InterviewPrompt("comm_clarity", "Behavioral (" + company + "): Tell me about a difficult bug or disagreement during a project using STAR (Situation, Task, Action, measurable Result).", List.of("situation", "action", "result", "learned"));
                default -> new InterviewPrompt("comm_clarity", "Describe a time you missed a deadline or received critical technical feedback. What concrete process did you change afterward?", List.of("ownership", "feedback", "change", "outcome"));
            };
            default -> switch (turnIndex) {
                case 0 -> new InterviewPrompt("os_concurrency_memory", "Technical Round (" + role + "): Explain the difference between processes and threads, race conditions, and how mutexes prevent data corruption.", List.of("memory", "thread", "mutex", "deadlock"));
                case 2 -> new InterviewPrompt("oop_pillars", "Explain how dependency inversion and polymorphism make backend services easier to test and evolve.", List.of("interface", "polymorphism", "coupling", "test"));
                default -> new InterviewPrompt("cn_http_tcp", "Trace what happens from typing an HTTPS API URL until your Spring Boot controller returns JSON.", List.of("dns", "tcp", "tls", "http"));
            };
        };
    }

    private String resolveDefaultFocus(User user, String mode) {
        if (user.getWeakAreas() != null && !user.getWeakAreas().isEmpty()) {
            return user.getWeakAreas().get(0);
        }
        return switch (mode) {
            case "sql" -> "Joins & Window Functions";
            case "coding" -> "Arrays, Hashing & Search";
            case "project" -> "Full-Stack Architecture";
            case "hr", "behavioral" -> "STAR Ownership & Collaboration";
            default -> "Core CS & DSA Foundations";
        };
    }

    private void insertTurn(UUID sessionId, UUID userId, int index, String type, String skillKey, String prompt, List<String> expected) {
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO interview_turns (id, session_id, user_id, turn_index, question_type, skill_key, prompt, expected_concepts, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())
            """);
            ps.setObject(1, UUID.randomUUID());
            ps.setObject(2, sessionId);
            ps.setObject(3, userId);
            ps.setInt(4, index);
            ps.setString(5, type);
            ps.setString(6, skillKey);
            ps.setString(7, prompt);
            ps.setArray(8, connection.createArrayOf("text", expected.toArray(new String[0])));
            return ps;
        });
    }

    private List<Map<String, Object>> listSessions(User user, int limit) {
        return jdbcTemplate.query(
                "SELECT * FROM interview_sessions WHERE user_id = ? ORDER BY started_at DESC LIMIT ?",
                (rs, rowNum) -> mapSessionRow(rs),
                user.getId(), Math.clamp(limit, 1, 30)
        );
    }

    private Map<String, Object> mapSessionRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getObject("id", UUID.class).toString());
        m.put("mode", rs.getString("mode"));
        m.put("targetRole", rs.getString("target_role"));
        m.put("companyName", rs.getString("company_name"));
        m.put("focusTopic", rs.getString("focus_topic"));
        m.put("status", rs.getString("status"));
        m.put("currentQuestionIndex", rs.getInt("current_question_index"));
        m.put("overallScore", rs.getObject("overall_score"));
        m.put("technicalScore", rs.getObject("technical_score"));
        m.put("clarityScore", rs.getObject("clarity_score"));
        m.put("structureScore", rs.getObject("structure_score"));
        m.put("communicationScore", rs.getObject("communication_score"));
        m.put("approachScore", rs.getObject("approach_score"));
        m.put("recurringWeaknesses", JsonUtil.toList(rs.getString("recurring_weaknesses"), String.class));
        m.put("actionableFeedback", JsonUtil.toList(rs.getString("actionable_feedback"), String.class));
        Timestamp sa = rs.getTimestamp("started_at");
        if (sa != null) m.put("startedAt", sa.toInstant().atOffset(ZoneOffset.UTC).toString());
        Timestamp ca = rs.getTimestamp("completed_at");
        if (ca != null) m.put("completedAt", ca.toInstant().atOffset(ZoneOffset.UTC).toString());
        return m;
    }

    private double metric(Map<String, Object> map, String key, double fallback) {
        if (map != null && map.get(key) instanceof Number n) {
            return round1(Math.max(0.0, Math.min(100.0, n.doubleValue())));
        }
        return fallback;
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private String trimOrDefault(Object raw, String def) {
        if (raw == null) return def;
        String s = String.valueOf(raw).trim();
        return s.isEmpty() ? def : s;
    }
}
