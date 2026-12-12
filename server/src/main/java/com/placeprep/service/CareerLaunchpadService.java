package com.placeprep.service;

import com.placeprep.exception.AppException;
import com.placeprep.model.User;
import com.placeprep.model.blueprint.CompanyBlueprint;
import com.placeprep.util.JsonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Array;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class CareerLaunchpadService {

    private static final Set<String> ALLOWED_STAGES = Set.of(
            "saved", "applied", "oa", "technical", "hr", "offer", "rejected", "withdrawn"
    );

    private final JdbcTemplate jdbcTemplate;
    private final RoleResearchService roleResearchService;
    private final IntelligenceService intelligenceService;
    private final AiService aiService;

    @Autowired
    public CareerLaunchpadService(
            JdbcTemplate jdbcTemplate,
            RoleResearchService roleResearchService,
            @Lazy IntelligenceService intelligenceService,
            @Lazy AiService aiService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.roleResearchService = roleResearchService;
        this.intelligenceService = intelligenceService;
        this.aiService = aiService;
    }

    // ==================== APPLICATION TRACKER ====================

    public Map<String, Object> getApplicationsOverview(User user) {
        List<Map<String, Object>> apps = listApplications(user);
        Map<String, Integer> byStage = new LinkedHashMap<>();
        for (String st : ALLOWED_STAGES) {
            byStage.put(st, 0);
        }
        int activePipeline = 0;
        int offers = 0;
        int responded = 0;
        int submitted = 0;
        List<Map<String, Object>> upcomingInterviews = new ArrayList<>();

        for (Map<String, Object> app : apps) {
            String stage = String.valueOf(app.getOrDefault("stage", "saved")).toLowerCase();
            byStage.put(stage, byStage.getOrDefault(stage, 0) + 1);
            if (!"saved".equals(stage)) submitted++;
            if (List.of("oa", "technical", "hr", "offer").contains(stage)) responded++;
            if ("offer".equals(stage)) offers++;
            if (List.of("applied", "oa", "technical", "hr").contains(stage)) activePipeline++;
            if (app.get("nextInterviewAt") != null && List.of("oa", "technical", "hr").contains(stage)) {
                upcomingInterviews.add(app);
            }
        }

        double responseRate = submitted > 0 ? Math.round((responded * 1000.0) / submitted) / 10.0 : 0.0;
        double offerRate = submitted > 0 ? Math.round((offers * 1000.0) / submitted) / 10.0 : 0.0;

        Map<String, Object> analytics = new LinkedHashMap<>();
        analytics.put("total", apps.size());
        analytics.put("submitted", submitted);
        analytics.put("activePipeline", activePipeline);
        analytics.put("offers", offers);
        analytics.put("responseRate", responseRate);
        analytics.put("offerRate", offerRate);
        analytics.put("byStage", byStage);
        analytics.put("upcomingInterviews", upcomingInterviews);

        return Map.of("applications", apps, "analytics", analytics);
    }

    public List<Map<String, Object>> listApplications(User user) {
        return jdbcTemplate.query(
                "SELECT * FROM job_applications WHERE user_id = ? ORDER BY COALESCE(next_interview_at, updated_at) DESC, created_at DESC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getObject("id", UUID.class).toString());
                    m.put("companyName", rs.getString("company_name"));
                    m.put("position", rs.getString("position"));
                    m.put("companySlug", rs.getString("company_slug"));
                    m.put("stage", rs.getString("stage"));
                    Date ad = rs.getDate("applied_date");
                    m.put("appliedDate", ad != null ? ad.toLocalDate().toString() : null);
                    Timestamp ni = rs.getTimestamp("next_interview_at");
                    m.put("nextInterviewAt", ni != null ? ni.toInstant().atOffset(ZoneOffset.UTC).toString() : null);
                    m.put("salaryCtc", rs.getString("salary_ctc"));
                    m.put("location", rs.getString("location"));
                    m.put("jobUrl", rs.getString("job_url"));
                    UUID rid = rs.getObject("resume_id", UUID.class);
                    m.put("resumeId", rid != null ? rid.toString() : null);
                    m.put("notes", rs.getString("notes"));
                    Timestamp rem = rs.getTimestamp("reminder_at");
                    m.put("reminderAt", rem != null ? rem.toInstant().atOffset(ZoneOffset.UTC).toString() : null);
                    m.put("outcomeNotes", rs.getString("outcome_notes"));
                    Timestamp ca = rs.getTimestamp("created_at");
                    if (ca != null) m.put("createdAt", ca.toInstant().atOffset(ZoneOffset.UTC).toString());
                    Timestamp ua = rs.getTimestamp("updated_at");
                    if (ua != null) m.put("updatedAt", ua.toInstant().atOffset(ZoneOffset.UTC).toString());
                    return m;
                },
                user.getId()
        );
    }

    public Map<String, Object> createApplication(User user, Map<String, Object> req) {
        String companyName = req != null ? String.valueOf(req.getOrDefault("companyName", "")).trim() : "";
        String position = req != null ? String.valueOf(req.getOrDefault("position", "")).trim() : "";
        if (companyName.isEmpty() || position.isEmpty()) {
            throw new AppException("Company name and position are required.", HttpStatus.BAD_REQUEST);
        }
        String stage = String.valueOf(req.getOrDefault("stage", "applied")).trim().toLowerCase();
        if (!ALLOWED_STAGES.contains(stage)) {
            throw new AppException("Unsupported application stage: " + stage, HttpStatus.BAD_REQUEST);
        }

        UUID id = UUID.randomUUID();
        String slug = companyName.toLowerCase().replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        LocalDate appliedDate = parseLocalDate(req.get("appliedDate"), !"saved".equals(stage) ? LocalDate.now() : null);
        OffsetDateTime nextInterviewAt = parseDateTime(req.get("nextInterviewAt"));
        OffsetDateTime reminderAt = parseDateTime(req.get("reminderAt"));
        UUID resumeId = parseUuid(req.get("resumeId"));

        String sql = """
            INSERT INTO job_applications (
                id, user_id, company_name, position, company_slug, stage,
                applied_date, next_interview_at, salary_ctc, location, job_url,
                resume_id, notes, reminder_at, outcome_notes, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
        """;

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql);
            ps.setObject(1, id);
            ps.setObject(2, user.getId());
            ps.setString(3, companyName);
            ps.setString(4, position);
            ps.setString(5, slug);
            ps.setString(6, stage);
            ps.setDate(7, appliedDate != null ? Date.valueOf(appliedDate) : null);
            ps.setTimestamp(8, nextInterviewAt != null ? Timestamp.from(nextInterviewAt.toInstant()) : null);
            ps.setString(9, trimOrNull(req.get("salaryCtc")));
            ps.setString(10, trimOrNull(req.get("location")));
            ps.setString(11, trimOrNull(req.get("jobUrl")));
            ps.setObject(12, resumeId);
            ps.setString(13, trimOrNull(req.get("notes")));
            ps.setTimestamp(14, reminderAt != null ? Timestamp.from(reminderAt.toInstant()) : null);
            ps.setString(15, trimOrNull(req.get("outcomeNotes")));
            return ps;
        });

        return getApplicationsOverview(user);
    }

    public Map<String, Object> updateApplication(User user, UUID id, Map<String, Object> req) {
        List<Map<String, Object>> existing = jdbcTemplate.queryForList(
                "SELECT id FROM job_applications WHERE id = ? AND user_id = ?", id, user.getId()
        );
        if (existing.isEmpty()) {
            throw new AppException("Application record not found.", HttpStatus.NOT_FOUND);
        }

        String stage = req.get("stage") != null ? String.valueOf(req.get("stage")).trim().toLowerCase() : null;
        if (stage != null && !ALLOWED_STAGES.contains(stage)) {
            throw new AppException("Unsupported application stage: " + stage, HttpStatus.BAD_REQUEST);
        }

        OffsetDateTime nextInterviewAt = parseDateTime(req.get("nextInterviewAt"));
        OffsetDateTime reminderAt = parseDateTime(req.get("reminderAt"));
        LocalDate appliedDate = parseLocalDate(req.get("appliedDate"), null);

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                UPDATE job_applications SET
                    company_name = COALESCE(?, company_name),
                    position = COALESCE(?, position),
                    stage = COALESCE(?, stage),
                    applied_date = COALESCE(?, applied_date),
                    next_interview_at = COALESCE(?, next_interview_at),
                    salary_ctc = COALESCE(?, salary_ctc),
                    location = COALESCE(?, location),
                    job_url = COALESCE(?, job_url),
                    notes = COALESCE(?, notes),
                    reminder_at = COALESCE(?, reminder_at),
                    outcome_notes = COALESCE(?, outcome_notes),
                    updated_at = NOW()
                WHERE id = ? AND user_id = ?
            """);
            ps.setString(1, trimOrNull(req.get("companyName")));
            ps.setString(2, trimOrNull(req.get("position")));
            ps.setString(3, stage);
            ps.setDate(4, appliedDate != null ? Date.valueOf(appliedDate) : null);
            ps.setTimestamp(5, nextInterviewAt != null ? Timestamp.from(nextInterviewAt.toInstant()) : null);
            ps.setString(6, trimOrNull(req.get("salaryCtc")));
            ps.setString(7, trimOrNull(req.get("location")));
            ps.setString(8, trimOrNull(req.get("jobUrl")));
            ps.setString(9, trimOrNull(req.get("notes")));
            ps.setTimestamp(10, reminderAt != null ? Timestamp.from(reminderAt.toInstant()) : null);
            ps.setString(11, trimOrNull(req.get("outcomeNotes")));
            ps.setObject(12, id);
            ps.setObject(13, user.getId());
            return ps;
        });

        return getApplicationsOverview(user);
    }

    public Map<String, Object> deleteApplication(User user, UUID id) {
        int deleted = jdbcTemplate.update("DELETE FROM job_applications WHERE id = ? AND user_id = ?", id, user.getId());
        if (deleted == 0) {
            throw new AppException("Application record not found.", HttpStatus.NOT_FOUND);
        }
        return getApplicationsOverview(user);
    }

    // ==================== COMPANY PREPARATION TRACKS ====================

    public Map<String, Object> listCompanyTracks(User user) {
        List<String> keys = List.of("microsoft", "standard_sde");
        Map<String, Object> intel = intelligenceService != null ? intelligenceService.getIntelligenceOverview(user) : Map.of();
        @SuppressWarnings("unchecked")
        List<String> weakTopics = (List<String>) intel.getOrDefault("weakTopics", List.of());

        List<Map<String, Object>> tracks = new ArrayList<>();
        for (String key : keys) {
            CompanyBlueprint bp = roleResearchService.findBlueprint(key).orElse(null);
            if (bp == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("companyId", bp.companyId());
            item.put("displayName", bp.displayName());
            item.put("assessmentPlatform", bp.assessmentPlatform());
            item.put("stageCount", bp.stages() != null ? bp.stages().size() : 0);
            item.put("roleSkills", bp.roleSkills());
            item.put("highFrequencyLeetCodeIds", bp.highFrequencyLeetCodeIds());
            item.put("verifiedDocs", bp.verifiedDocs());
            item.put("provenance", "curated_blueprint");
            item.put("priorityGaps", weakTopics);
            tracks.add(item);
        }

        return Map.of(
                "tracks", tracks,
                "customTrackSupported", true,
                "provenanceNote", "Curated company tracks link official career documentation; custom company tracks clearly label AI-synthesized preparation steps."
        );
    }

    public Map<String, Object> getCompanyTrackDetail(User user, String companyKey, String targetRole) {
        String safeKey = companyKey != null ? companyKey.trim() : "standard_sde";
        Optional<CompanyBlueprint> matchedBp = roleResearchService.findBlueprint(safeKey);
        boolean isCuratedMatch = matchedBp.isPresent();
        CompanyBlueprint bp = matchedBp.orElseGet(() -> roleResearchService.getBlueprintOrDefault(safeKey));

        String effectiveRole = targetRole != null && !targetRole.isBlank()
                ? targetRole
                : (user.getTargetRole() != null ? user.getTargetRole() : "SDE");
        RoleResearchService.ResearchReport report = roleResearchService.conductResearch(Map.of(
                "companyName", bp != null && isCuratedMatch ? bp.displayName() : safeKey,
                "targetRole", effectiveRole
        ));

        Map<String, Object> intel = intelligenceService != null ? intelligenceService.getIntelligenceOverview(user) : Map.of();

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("companyKey", safeKey);
        detail.put("displayName", bp != null && isCuratedMatch ? bp.displayName() : safeKey);
        detail.put("provenance", isCuratedMatch ? "curated_blueprint" : "ai_generated_guidance");
        detail.put("provenanceDisclaimer", isCuratedMatch
                ? "Verified against curated company hiring documentation."
                : "No company-specific curated blueprint on file; using general software engineering blueprint plus role competencies.");
        detail.put("assessmentPlatform", bp != null ? bp.assessmentPlatform() : "Standard Online Assessment");
        detail.put("stages", bp != null ? bp.stages() : List.of());
        detail.put("roleSkills", bp != null ? bp.roleSkills() : List.of());
        detail.put("behavioralFramework", bp != null ? bp.behavioralFramework() : null);
        detail.put("highFrequencyLeetCodeIds", bp != null ? bp.highFrequencyLeetCodeIds() : List.of());
        detail.put("verifiedDocs", bp != null ? bp.verifiedDocs() : List.of());
        detail.put("researchReport", report.toMap());
        detail.put("studentWeakTopics", intel.getOrDefault("weakTopics", List.of()));
        detail.put("readinessConfidence", intel.getOrDefault("confidenceLevel", "insufficient"));
        return detail;
    }

    // ==================== PROJECT PORTFOLIO EVALUATOR ====================

    public List<Map<String, Object>> listProjectEvaluations(User user) {
        return jdbcTemplate.query(
                "SELECT * FROM project_evaluations WHERE user_id = ? ORDER BY created_at DESC LIMIT 20",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getObject("id", UUID.class).toString());
                    m.put("projectTitle", rs.getString("project_title"));
                    List<String> stack = new ArrayList<>();
                    Array arr = rs.getArray("tech_stack");
                    if (arr != null && arr.getArray() instanceof String[] s) stack.addAll(Arrays.asList(s));
                    m.put("techStack", stack);
                    m.put("description", rs.getString("description"));
                    m.put("repoUrl", rs.getString("repo_url"));
                    m.put("depthScore", rs.getInt("depth_score"));
                    m.put("impactScore", rs.getInt("impact_score"));
                    m.put("overallScore", rs.getInt("overall_score"));
                    m.put("missingDepth", JsonUtil.toList(rs.getString("missing_depth"), String.class));
                    m.put("suggestedBullets", JsonUtil.toList(rs.getString("suggested_bullets"), String.class));
                    m.put("interviewQuestions", JsonUtil.toList(rs.getString("interview_questions"), String.class));
                    m.put("summary", rs.getString("summary"));
                    m.put("aiGenerated", rs.getBoolean("ai_generated"));
                    Timestamp ca = rs.getTimestamp("created_at");
                    if (ca != null) m.put("createdAt", ca.toInstant().atOffset(ZoneOffset.UTC).toString());
                    return m;
                },
                user.getId()
        );
    }

    public Map<String, Object> evaluateProject(User user, Map<String, Object> req) {
        String title = req != null ? String.valueOf(req.getOrDefault("projectTitle", "")).trim() : "";
        String description = req != null ? String.valueOf(req.getOrDefault("description", "")).trim() : "";
        if (title.isEmpty() || description.length() < 20) {
            throw new AppException("Provide a project title and a description (min 20 characters).", HttpStatus.BAD_REQUEST);
        }
        String repoUrl = trimOrNull(req.get("repoUrl"));
        List<String> stack = new ArrayList<>();
        if (req.get("techStack") instanceof List<?> rawList) {
            for (Object o : rawList) {
                if (o != null && !String.valueOf(o).isBlank()) stack.add(String.valueOf(o).trim());
            }
        } else if (req.get("techStack") instanceof String s && !s.isBlank()) {
            for (String part : s.split(",")) {
                if (!part.isBlank()) stack.add(part.trim());
            }
        }

        // Deterministic engineering rubric
        String lower = description.toLowerCase();
        boolean hasMetrics = lower.matches(".*\\d+\\s*(%|ms|s|x|users|requests|rows|mb|kb|req/s).*");
        boolean hasArchitecture = lower.contains("api") || lower.contains("schema") || lower.contains("cache")
                || lower.contains("queue") || lower.contains("index") || lower.contains("auth") || lower.contains("postgres");
        boolean hasTestingOrReliability = lower.contains("test") || lower.contains("retry") || lower.contains("latency")
                || lower.contains("docker") || lower.contains("ci");

        int depthScore = Math.min(100, 40 + (stack.size() >= 3 ? 15 : 6) + (hasArchitecture ? 25 : 0) + (hasTestingOrReliability ? 15 : 0) + (repoUrl != null ? 5 : 0));
        int impactScore = Math.min(100, 35 + (hasMetrics ? 40 : 0) + (description.length() >= 140 ? 20 : 8));
        int overallScore = (int) Math.round(depthScore * 0.55 + impactScore * 0.45);

        List<String> missingDepth = new ArrayList<>();
        if (!hasMetrics) missingDepth.add("Add quantifiable impact (e.g., latency reduction, users served, query speedup, test coverage).");
        if (!hasArchitecture) missingDepth.add("Explain database schema, API boundaries, caching, or trade-offs behind your stack choice.");
        if (!hasTestingOrReliability) missingDepth.add("Mention automated tests, error handling, edge cases, or deployment reliability.");
        if (repoUrl == null) missingDepth.add("Attach a repository link or verifiable live demo for technical reviewers.");

        List<String> suggestedBullets = List.of(
                "Engineered " + title + " using " + (stack.isEmpty() ? "modern backend/frontend architecture" : String.join(", ", stack)) + " with structured validation and modular service boundaries.",
                "Highlight your exact ownership, bottleneck diagnosed, and measurable outcome (replace placeholder percentages with real measurements)."
        );
        List<String> interviewQuestions = List.of(
                "What was the hardest architectural trade-off you made while building " + title + "?",
                "How would " + title + " behave under 10x concurrent traffic or database failure?",
                "Why did you select " + (stack.isEmpty() ? "this tech stack" : stack.get(0)) + " over the primary alternative?"
        );
        String summary = "Technical depth " + depthScore + "/100, impact clarity " + impactScore + "/100. "
                + (missingDepth.isEmpty() ? "Strong engineering framing with clear architecture and metrics." : missingDepth.get(0));
        boolean aiUsed = false;

        if (aiService != null) {
            try {
                String prompt = "Evaluate this student software project for technical depth and resume/interview defense.\n" +
                        "Title: " + title + "\nTech Stack: " + stack + "\nDescription: " + description +
                        "\nReturn JSON only: {\"depthScore\": 0-100, \"impactScore\": 0-100, \"summary\": \"...\", " +
                        "\"missingDepth\": [\"...\"], \"suggestedBullets\": [\"...\"], \"interviewQuestions\": [\"...\"]}";
                String raw = aiService.completePrompt("You are a senior software engineering hiring panelist. Return strict JSON.", prompt);
                if (raw != null && raw.contains("{")) {
                    int s = raw.indexOf("{");
                    int e = raw.lastIndexOf("}");
                    if (e > s) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> parsed = JsonUtil.fromJson(raw.substring(s, e + 1), Map.class);
                        if (parsed != null && parsed.get("summary") != null) {
                            if (parsed.get("depthScore") instanceof Number dn) depthScore = Math.max(0, Math.min(100, dn.intValue()));
                            if (parsed.get("impactScore") instanceof Number im) impactScore = Math.max(0, Math.min(100, im.intValue()));
                            overallScore = (int) Math.round(depthScore * 0.55 + impactScore * 0.45);
                            summary = String.valueOf(parsed.get("summary"));
                            if (parsed.get("missingDepth") instanceof List<?> ml && !ml.isEmpty()) missingDepth = toStrings(ml);
                            if (parsed.get("suggestedBullets") instanceof List<?> bl && !bl.isEmpty()) suggestedBullets = toStrings(bl);
                            if (parsed.get("interviewQuestions") instanceof List<?> ql && !ql.isEmpty()) interviewQuestions = toStrings(ql);
                            aiUsed = true;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        UUID evalId = UUID.randomUUID();
        int finalDepth = depthScore;
        int finalImpact = impactScore;
        int finalOverall = overallScore;
        List<String> finalMissing = missingDepth;
        List<String> finalBullets = suggestedBullets;
        List<String> finalQuestions = interviewQuestions;
        String finalSummary = summary;
        boolean finalAi = aiUsed;

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO project_evaluations (
                    id, user_id, project_title, tech_stack, description, repo_url,
                    depth_score, impact_score, overall_score, missing_depth, suggested_bullets,
                    interview_questions, summary, ai_generated, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, ?, NOW())
            """);
            ps.setObject(1, evalId);
            ps.setObject(2, user.getId());
            ps.setString(3, title);
            ps.setArray(4, connection.createArrayOf("text", stack.toArray(new String[0])));
            ps.setString(5, description);
            ps.setString(6, repoUrl);
            ps.setInt(7, finalDepth);
            ps.setInt(8, finalImpact);
            ps.setInt(9, finalOverall);
            ps.setString(10, JsonUtil.toJson(finalMissing));
            ps.setString(11, JsonUtil.toJson(finalBullets));
            ps.setString(12, JsonUtil.toJson(finalQuestions));
            ps.setString(13, finalSummary);
            ps.setBoolean(14, finalAi);
            return ps;
        });

        if (intelligenceService != null) {
            intelligenceService.recordEvidence(
                    user.getId(),
                    "Project Architecture & Trade-off Defense",
                    "projects",
                    "project",
                    evalId,
                    overallScore >= 65,
                    overallScore,
                    "medium",
                    120,
                    finalMissing.isEmpty() ? null : finalMissing.get(0),
                    finalSummary
            );
        }

        return listProjectEvaluations(user).get(0);
    }

    public Map<String, Object> deleteProjectEvaluation(User user, UUID id) {
        int deleted = jdbcTemplate.update("DELETE FROM project_evaluations WHERE id = ? AND user_id = ?", id, user.getId());
        if (deleted == 0) {
            throw new AppException("Project evaluation not found.", HttpStatus.NOT_FOUND);
        }
        return Map.of("success", true, "deleted", deleted);
    }

    private List<String> toStrings(List<?> list) {
        List<String> out = new ArrayList<>();
        for (Object o : list) {
            if (o != null) out.add(String.valueOf(o));
        }
        return out;
    }

    private String trimOrNull(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        return s.isEmpty() ? null : s;
    }

    private UUID parseUuid(Object val) {
        if (val == null) return null;
        try {
            return UUID.fromString(String.valueOf(val).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate parseLocalDate(Object val, LocalDate fallback) {
        if (val == null || String.valueOf(val).isBlank()) return fallback;
        try {
            return LocalDate.parse(String.valueOf(val).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private OffsetDateTime parseDateTime(Object val) {
        if (val == null || String.valueOf(val).isBlank()) return null;
        try {
            return OffsetDateTime.parse(String.valueOf(val).trim());
        } catch (Exception e) {
            return null;
        }
    }
}
