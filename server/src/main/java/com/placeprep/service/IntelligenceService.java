package com.placeprep.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.exception.AppException;
import com.placeprep.model.User;
import com.placeprep.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class IntelligenceService {

    private static final Logger log = LoggerFactory.getLogger(IntelligenceService.class);

    public record DomainSpec(String key, String label, double weight) {}

    public record SkillSpec(
            String key,
            String name,
            String domain,
            List<String> prerequisites,
            String defaultResourceTitle,
            String defaultResourceUrl
    ) {}

    public static final List<DomainSpec> DOMAINS = List.of(
            new DomainSpec("dsa", "Data Structures & Algorithms", 0.24),
            new DomainSpec("sql_dbms", "SQL & DBMS", 0.12),
            new DomainSpec("oop", "Object-Oriented Programming", 0.08),
            new DomainSpec("os", "Operating Systems", 0.08),
            new DomainSpec("cn", "Computer Networks", 0.06),
            new DomainSpec("cs_fundamentals", "CS Fundamentals & Design", 0.08),
            new DomainSpec("aptitude", "Aptitude & Reasoning", 0.08),
            new DomainSpec("languages", "Programming Languages", 0.06),
            new DomainSpec("communication", "Communication", 0.05),
            new DomainSpec("projects", "Projects & Experience", 0.06),
            new DomainSpec("resume", "Resume & ATS", 0.04),
            new DomainSpec("interview", "Interview Performance", 0.05)
    );

    public static final List<SkillSpec> SKILL_CATALOG = List.of(
            new SkillSpec("arrays_hashing", "Arrays & Hashing", "dsa", List.of(), "NeetCode Arrays & Hashing", "https://neetcode.io/roadmap"),
            new SkillSpec("two_pointers", "Two Pointers", "dsa", List.of("arrays_hashing"), "Two Pointers Patterns", "https://leetcode.com/tag/two-pointers/"),
            new SkillSpec("sliding_window", "Sliding Window", "dsa", List.of("two_pointers"), "Sliding Window Guide", "https://leetcode.com/tag/sliding-window/"),
            new SkillSpec("binary_search", "Binary Search", "dsa", List.of("arrays_hashing"), "Binary Search Invariants", "https://leetcode.com/tag/binary-search/"),
            new SkillSpec("trees_bst", "Trees & BST", "dsa", List.of("arrays_hashing"), "Trees & Traversals", "https://leetcode.com/tag/tree/"),
            new SkillSpec("graphs_traversal", "Graphs (BFS/DFS/Shortest Path)", "dsa", List.of("trees_bst"), "Graph Algorithms", "https://leetcode.com/tag/graph/"),
            new SkillSpec("dp_1d", "Dynamic Programming (1D/2D)", "dsa", List.of("arrays_hashing", "binary_search"), "DP State Transitions", "https://leetcode.com/tag/dynamic-programming/"),
            new SkillSpec("heaps_greedy", "Heaps & Greedy", "dsa", List.of("arrays_hashing"), "Priority Queues & Greedy", "https://leetcode.com/tag/heap-priority-queue/"),
            new SkillSpec("sql_queries", "SQL Filtering & Aggregation", "sql_dbms", List.of(), "SQLBolt Foundations", "https://sqlbolt.com/"),
            new SkillSpec("sql_joins", "SQL Joins & Subqueries", "sql_dbms", List.of("sql_queries"), "PostgreSQL Joins Reference", "https://www.postgresql.org/docs/current/tutorial-join.html"),
            new SkillSpec("sql_window_cte", "CTEs & Window Functions", "sql_dbms", List.of("sql_joins"), "PostgreSQL Window Functions", "https://www.postgresql.org/docs/current/tutorial-window.html"),
            new SkillSpec("dbms_indexing_acid", "DBMS Normalization, Indexing & ACID", "sql_dbms", List.of("sql_joins"), "DBMS Transactions & B-Trees", "https://use-the-index-luke.com/"),
            new SkillSpec("oop_pillars", "OOP Principles & SOLID", "oop", List.of(), "SOLID & OOP Fundamentals", "https://refactoring.guru/design-patterns/what-is-pattern"),
            new SkillSpec("oop_design_patterns", "Object-Oriented Design Patterns", "oop", List.of("oop_pillars"), "Design Patterns Catalog", "https://refactoring.guru/design-patterns"),
            new SkillSpec("os_processes_threads", "Processes, Threads & Scheduling", "os", List.of(), "Operating Systems Three Easy Pieces", "https://pages.cs.wisc.edu/~remzi/OSTEP/"),
            new SkillSpec("os_concurrency_memory", "Synchronization, Deadlocks & Virtual Memory", "os", List.of("os_processes_threads"), "OSTEP Concurrency & Paging", "https://pages.cs.wisc.edu/~remzi/OSTEP/"),
            new SkillSpec("cn_http_tcp", "HTTP, DNS, TCP/IP & Networking", "cn", List.of(), "Computer Networking Fundamentals", "https://developer.mozilla.org/en-US/docs/Web/HTTP"),
            new SkillSpec("cs_system_design", "System Design & Scalability", "cs_fundamentals", List.of("dbms_indexing_acid", "cn_http_tcp"), "System Design Primer", "https://github.com/donnemartin/system-design-primer"),
            new SkillSpec("aptitude_quant", "Quantitative Aptitude", "aptitude", List.of(), "Quantitative Problem Drills", "https://www.indiabix.com/aptitude/questions-and-answers/"),
            new SkillSpec("aptitude_logical", "Logical & Analytical Reasoning", "aptitude", List.of(), "Logical Reasoning Practice", "https://www.indiabix.com/logical-reasoning/questions-and-answers/"),
            new SkillSpec("lang_proficiency", "Core Language Semantics (Java/Python/C++)", "languages", List.of(), "Language Memory & Collections", "https://docs.oracle.com/en/java/javase/21/docs/api/"),
            new SkillSpec("comm_clarity", "Structured Technical Communication", "communication", List.of(), "STAR & Structured Explanations", "https://www.techinterviewhandbook.org/behavioral-interview/"),
            new SkillSpec("project_depth", "Project Architecture & Trade-off Defense", "projects", List.of(), "Engineering Impact Framing", "https://www.techinterviewhandbook.org/resume/"),
            new SkillSpec("resume_ats", "Resume ATS Clarity & Measurable Impact", "resume", List.of(), "ATS Resume Checklist", "https://www.techinterviewhandbook.org/resume/"),
            new SkillSpec("interview_problem_solving", "Live Interview Problem Solving & Follow-ups", "interview", List.of("arrays_hashing", "comm_clarity"), "Mock Interview Playbook", "https://www.techinterviewhandbook.org/coding-interview-cheatsheet/")
    );

    private final JdbcTemplate jdbcTemplate;
    private final AiService aiService;
    private final ObjectMapper objectMapper;

    @Autowired
    public IntelligenceService(
            JdbcTemplate jdbcTemplate,
            @Lazy AiService aiService,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.aiService = aiService;
        this.objectMapper = objectMapper;
    }

    public IntelligenceService(JdbcTemplate jdbcTemplate) {
        this(jdbcTemplate, null, new ObjectMapper());
    }

    public SkillSpec inferSkill(String rawTopic, String fallbackDomain) {
        String text = rawTopic != null ? rawTopic.trim().toLowerCase() : "";
        if (text.contains("sliding")) return findSpec("sliding_window");
        if (text.contains("two pointer") || text.contains("two-pointer")) return findSpec("two_pointers");
        if (text.contains("binary search")) return findSpec("binary_search");
        if (text.contains("tree") || text.contains("bst") || text.contains("trie")) return findSpec("trees_bst");
        if (text.contains("graph") || text.contains("bfs") || text.contains("dfs") || text.contains("dijkstra") || text.contains("topo")) return findSpec("graphs_traversal");
        if (text.contains("dp") || text.contains("dynamic programming") || text.contains("knapsack") || text.contains("memo")) return findSpec("dp_1d");
        if (text.contains("heap") || text.contains("greedy") || text.contains("priority queue")) return findSpec("heaps_greedy");
        if (text.contains("array") || text.contains("hash") || text.contains("string") || text.contains("linked list") || text.contains("stack")) return findSpec("arrays_hashing");

        if (text.contains("window") || text.contains("cte") || text.contains("rank")) return findSpec("sql_window_cte");
        if (text.contains("join") || text.contains("subquery")) return findSpec("sql_joins");
        if (text.contains("index") || text.contains("acid") || text.contains("normal") || text.contains("dbms") || text.contains("transaction")) return findSpec("dbms_indexing_acid");
        if (text.contains("sql") || text.contains("postgres") || text.contains("mysql") || text.contains("query")) return findSpec("sql_queries");

        if (text.contains("design pattern") || text.contains("singleton") || text.contains("factory")) return findSpec("oop_design_patterns");
        if (text.contains("oop") || text.contains("solid") || text.contains("inheritance") || text.contains("polymorphism")) return findSpec("oop_pillars");

        if (text.contains("deadlock") || text.contains("mutex") || text.contains("semaphore") || text.contains("paging") || text.contains("virtual memory") || text.contains("concurrency")) return findSpec("os_concurrency_memory");
        if (text.contains("os") || text.contains("operating system") || text.contains("process") || text.contains("thread") || text.contains("schedul")) return findSpec("os_processes_threads");

        if (text.contains("tcp") || text.contains("http") || text.contains("dns") || text.contains("network") || text.contains("osi") || text.contains("tls")) return findSpec("cn_http_tcp");
        if (text.contains("system design") || text.contains("scalab") || text.contains("cache") || text.contains("load balanc")) return findSpec("cs_system_design");

        if (text.contains("logic") || text.contains("puzzle") || text.contains("syllogism")) return findSpec("aptitude_logical");
        if (text.contains("aptitude") || text.contains("quant") || text.contains("probability") || text.contains("permutation")) return findSpec("aptitude_quant");

        if (text.contains("java") || text.contains("python") || text.contains("c++") || text.contains("typescript") || text.contains("language")) return findSpec("lang_proficiency");
        if (text.contains("resume") || text.contains("ats")) return findSpec("resume_ats");
        if (text.contains("project") || text.contains("portfolio")) return findSpec("project_depth");
        if (text.contains("hr") || text.contains("behavioral") || text.contains("communication") || text.contains("star")) return findSpec("comm_clarity");
        if (text.contains("interview") || text.contains("mock")) return findSpec("interview_problem_solving");

        if (fallbackDomain != null) {
            return switch (fallbackDomain.toLowerCase()) {
                case "sql", "sql_dbms", "dbms" -> findSpec("sql_queries");
                case "oop" -> findSpec("oop_pillars");
                case "os" -> findSpec("os_processes_threads");
                case "cn" -> findSpec("cn_http_tcp");
                case "cs_fundamentals", "core" -> findSpec("cs_system_design");
                case "aptitude" -> findSpec("aptitude_quant");
                case "languages" -> findSpec("lang_proficiency");
                case "communication" -> findSpec("comm_clarity");
                case "projects", "project" -> findSpec("project_depth");
                case "resume" -> findSpec("resume_ats");
                case "interview", "mockinterview" -> findSpec("interview_problem_solving");
                default -> findSpec("arrays_hashing");
            };
        }
        return findSpec("arrays_hashing");
    }

    private SkillSpec findSpec(String key) {
        return SKILL_CATALOG.stream()
                .filter(s -> s.key().equals(key))
                .findFirst()
                .orElse(SKILL_CATALOG.get(0));
    }

    public static String confidenceForCount(int evidenceCount) {
        if (evidenceCount <= 0) return "insufficient";
        if (evidenceCount <= 2) return "low";
        if (evidenceCount <= 6) return "moderate";
        return "high";
    }

    public static String nextDifficulty(String current, double score, int repetitions, int consecutiveFailures) {
        String curr = current != null ? current.toLowerCase() : "easy";
        if (consecutiveFailures >= 2 || score < 45.0) {
            return switch (curr) {
                case "hard" -> "medium";
                default -> "easy";
            };
        }
        if (score >= 78.0 && repetitions >= 2) {
            return switch (curr) {
                case "easy" -> "medium";
                default -> "hard";
            };
        }
        return curr;
    }

    /**
     * SM-2 spaced repetition calculation returning [newEaseFactor, newIntervalDays, newRepetitions].
     */
    public static double[] computeSm2(double currentEase, int currentInterval, int currentReps, int quality) {
        int q = Math.max(0, Math.min(5, quality));
        double ef = Math.max(1.3, currentEase + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)));
        int reps;
        int interval;
        if (q < 3) {
            reps = 0;
            interval = 1;
        } else {
            reps = currentReps + 1;
            if (reps == 1) {
                interval = 1;
            } else if (reps == 2) {
                interval = 6;
            } else {
                interval = Math.max(1, (int) Math.round(currentInterval * ef));
            }
        }
        return new double[]{Math.round(ef * 100.0) / 100.0, interval, reps};
    }

    public void recordEvidence(
            UUID userId,
            String rawTopic,
            String fallbackDomain,
            String sourceType,
            UUID sourceId,
            boolean isCorrect,
            double score,
            String difficulty,
            int timeTakenSeconds,
            String mistakeTag,
            String notes
    ) {
        if (jdbcTemplate == null || userId == null) return;
        SkillSpec spec = inferSkill(rawTopic, fallbackDomain);
        double clampedScore = Math.max(0.0, Math.min(100.0, score));
        String effectiveDiff = (difficulty != null && !difficulty.isBlank()) ? difficulty.toLowerCase() : "medium";
        int safeTime = Math.max(0, timeTakenSeconds);

        try {
            jdbcTemplate.update(
                    "INSERT INTO skill_evidence_events (id, user_id, skill_key, domain, source_type, source_id, is_correct, score, difficulty, time_taken_seconds, mistake_tag, notes, created_at) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())",
                    UUID.randomUUID(),
                    userId,
                    spec.key(),
                    spec.domain(),
                    sourceType != null ? sourceType : "assessment",
                    sourceId,
                    isCorrect,
                    clampedScore,
                    effectiveDiff,
                    safeTime,
                    mistakeTag != null && !mistakeTag.isBlank() ? mistakeTag.trim() : null,
                    notes
            );

            List<Map<String, Object>> existingRows = jdbcTemplate.queryForList(
                    "SELECT mastery_score, evidence_count, correct_count, attempt_count, avg_time_seconds, difficulty_level, consecutive_failures, recurring_mistakes, ease_factor, interval_days, repetitions " +
                            "FROM skill_mastery WHERE user_id = ? AND skill_key = ?",
                    userId, spec.key()
            );

            double prevScore = 0.0;
            int evidenceCount = 0;
            int correctCount = 0;
            int attemptCount = 0;
            int avgTime = safeTime;
            String currDiff = "easy";
            int consecutiveFailures = 0;
            List<String> mistakes = new ArrayList<>();
            double ease = 2.5;
            int interval = 1;
            int reps = 0;

            if (!existingRows.isEmpty()) {
                Map<String, Object> r = existingRows.get(0);
                prevScore = ((Number) r.getOrDefault("mastery_score", 0.0)).doubleValue();
                evidenceCount = ((Number) r.getOrDefault("evidence_count", 0)).intValue();
                correctCount = ((Number) r.getOrDefault("correct_count", 0)).intValue();
                attemptCount = ((Number) r.getOrDefault("attempt_count", 0)).intValue();
                avgTime = ((Number) r.getOrDefault("avg_time_seconds", 0)).intValue();
                currDiff = String.valueOf(r.getOrDefault("difficulty_level", "easy"));
                consecutiveFailures = ((Number) r.getOrDefault("consecutive_failures", 0)).intValue();
                Object rawMistakes = r.get("recurring_mistakes");
                if (rawMistakes instanceof Array sqlArr) {
                    try {
                        Object arr = sqlArr.getArray();
                        if (arr instanceof String[] sArr) {
                            mistakes.addAll(Arrays.asList(sArr));
                        }
                    } catch (Exception ignored) {}
                }
                ease = ((Number) r.getOrDefault("ease_factor", 2.5)).doubleValue();
                interval = ((Number) r.getOrDefault("interval_days", 1)).intValue();
                reps = ((Number) r.getOrDefault("repetitions", 0)).intValue();
            }

            int newEvidence = evidenceCount + 1;
            int newAttempts = attemptCount + 1;
            int newCorrect = correctCount + (isCorrect ? 1 : 0);
            double newAvgTime = evidenceCount == 0
                    ? safeTime
                    : Math.round(((avgTime * evidenceCount) + safeTime) / (double) newEvidence);
            double difficultyFactor = switch (effectiveDiff) {
                case "hard" -> 1.05;
                case "easy" -> 0.92;
                default -> 1.0;
            };
            double adjustedSample = Math.min(100.0, clampedScore * difficultyFactor);
            double newMastery = evidenceCount == 0
                    ? Math.round(adjustedSample * 10.0) / 10.0
                    : Math.round((prevScore * 0.62 + adjustedSample * 0.38) * 10.0) / 10.0;

            int newFailures = isCorrect ? 0 : consecutiveFailures + 1;
            if (!isCorrect && mistakeTag != null && !mistakeTag.isBlank()) {
                String cleanTag = mistakeTag.trim();
                mistakes.remove(cleanTag);
                mistakes.add(0, cleanTag);
                if (mistakes.size() > 5) {
                    mistakes = new ArrayList<>(mistakes.subList(0, 5));
                }
            }

            int sm2Quality = !isCorrect ? (clampedScore >= 40 ? 2 : 1)
                    : (clampedScore >= 88 ? 5 : clampedScore >= 72 ? 4 : 3);
            double[] sm2 = computeSm2(ease, interval, reps, sm2Quality);
            double newEase = sm2[0];
            int newInterval = (int) sm2[1];
            int newReps = (int) sm2[2];
            String nextDiff = nextDifficulty(currDiff, adjustedSample, newReps, newFailures);
            String confidence = confidenceForCount(newEvidence);
            String status;
            if (newMastery >= 75.0 && newEvidence >= 2) {
                status = "mastered";
            } else if (newMastery >= 55.0) {
                status = "improving";
            } else {
                status = "weak";
            }

            OffsetDateTime nextReview = OffsetDateTime.now(ZoneOffset.UTC).plusDays(newInterval);

            String upsertSql = """
                INSERT INTO skill_mastery (
                    id, user_id, skill_key, skill_name, domain, prerequisite_keys,
                    mastery_score, confidence_level, evidence_count, correct_count, attempt_count,
                    avg_time_seconds, difficulty_level, consecutive_failures, recurring_mistakes,
                    status, last_assessed_at, next_review_at, ease_factor, interval_days, repetitions, updated_at
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, NOW(), ?, ?, ?, ?, NOW()
                )
                ON CONFLICT (user_id, skill_key) DO UPDATE SET
                    skill_name = EXCLUDED.skill_name,
                    domain = EXCLUDED.domain,
                    prerequisite_keys = EXCLUDED.prerequisite_keys,
                    mastery_score = EXCLUDED.mastery_score,
                    confidence_level = EXCLUDED.confidence_level,
                    evidence_count = EXCLUDED.evidence_count,
                    correct_count = EXCLUDED.correct_count,
                    attempt_count = EXCLUDED.attempt_count,
                    avg_time_seconds = EXCLUDED.avg_time_seconds,
                    difficulty_level = EXCLUDED.difficulty_level,
                    consecutive_failures = EXCLUDED.consecutive_failures,
                    recurring_mistakes = EXCLUDED.recurring_mistakes,
                    status = EXCLUDED.status,
                    last_assessed_at = NOW(),
                    next_review_at = EXCLUDED.next_review_at,
                    ease_factor = EXCLUDED.ease_factor,
                    interval_days = EXCLUDED.interval_days,
                    repetitions = EXCLUDED.repetitions,
                    updated_at = NOW()
            """;

            List<String> finalMistakes = mistakes;
            jdbcTemplate.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(upsertSql);
                ps.setObject(1, UUID.randomUUID());
                ps.setObject(2, userId);
                ps.setString(3, spec.key());
                ps.setString(4, spec.name());
                ps.setString(5, spec.domain());
                ps.setArray(6, connection.createArrayOf("text", spec.prerequisites().toArray(new String[0])));
                ps.setDouble(7, newMastery);
                ps.setString(8, confidence);
                ps.setInt(9, newEvidence);
                ps.setInt(10, newCorrect);
                ps.setInt(11, newAttempts);
                ps.setInt(12, (int) newAvgTime);
                ps.setString(13, nextDiff);
                ps.setInt(14, newFailures);
                ps.setArray(15, connection.createArrayOf("text", finalMistakes.toArray(new String[0])));
                ps.setString(16, status);
                ps.setTimestamp(17, Timestamp.from(nextReview.toInstant()));
                ps.setDouble(18, newEase);
                ps.setInt(19, newInterval);
                ps.setInt(20, newReps);
                return ps;
            });

            syncUserWeakAndStrongTopics(userId);
        } catch (Exception e) {
            log.warn("[IntelligenceService] Failed recording evidence for skill {}: {}", spec.key(), e.getMessage());
        }
    }

    public void syncUserWeakAndStrongTopics(UUID userId) {
        if (jdbcTemplate == null || userId == null) return;
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT skill_name, status, mastery_score FROM skill_mastery WHERE user_id = ? AND evidence_count > 0 ORDER BY mastery_score ASC",
                    userId
            );
            List<String> weak = new ArrayList<>();
            List<String> strong = new ArrayList<>();
            for (Map<String, Object> r : rows) {
                String name = String.valueOf(r.get("skill_name"));
                String status = String.valueOf(r.get("status"));
                if ("weak".equals(status) && weak.size() < 6) {
                    weak.add(name);
                } else if ("mastered".equals(status) && strong.size() < 6) {
                    strong.add(name);
                }
            }
            jdbcTemplate.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(
                        "UPDATE users SET weak_areas = ?, strong_topics = ?, updated_at = NOW() WHERE id = ?"
                );
                ps.setArray(1, connection.createArrayOf("text", weak.toArray(new String[0])));
                ps.setArray(2, connection.createArrayOf("text", strong.toArray(new String[0])));
                ps.setObject(3, userId);
                return ps;
            });
        } catch (Exception e) {
            log.warn("[IntelligenceService] Unable to sync weak/strong topics: {}", e.getMessage());
        }
    }

    public Map<String, Object> getIntelligenceOverview(User user) {
        Map<String, Map<String, Object>> storedByKey = loadStoredSkills(user.getId());

        List<Map<String, Object>> skillNodes = new ArrayList<>();
        List<String> weakTopics = new ArrayList<>();
        List<String> improvingTopics = new ArrayList<>();
        List<String> masteredTopics = new ArrayList<>();
        Set<String> recurringMistakes = new LinkedHashSet<>();

        int totalEvidence = 0;
        for (SkillSpec spec : SKILL_CATALOG) {
            Map<String, Object> row = storedByKey.get(spec.key());
            int evidence = row != null ? ((Number) row.get("evidenceCount")).intValue() : 0;
            double score = row != null ? ((Number) row.get("masteryScore")).doubleValue() : 0.0;
            String status = row != null ? String.valueOf(row.get("status")) : "untested";
            String confidence = row != null ? String.valueOf(row.get("confidenceLevel")) : "insufficient";
            String difficulty = row != null ? String.valueOf(row.get("difficultyLevel")) : "easy";
            int avgTime = row != null ? ((Number) row.get("avgTimeSeconds")).intValue() : 0;
            int correct = row != null ? ((Number) row.get("correctCount")).intValue() : 0;
            int attempts = row != null ? ((Number) row.get("attemptCount")).intValue() : 0;
            @SuppressWarnings("unchecked")
            List<String> mistakes = row != null ? (List<String>) row.getOrDefault("recurringMistakes", List.of()) : List.of();
            String nextReviewAt = row != null ? (String) row.get("nextReviewAt") : null;

            totalEvidence += evidence;
            recurringMistakes.addAll(mistakes);

            boolean prerequisiteWeak = false;
            for (String prereq : spec.prerequisites()) {
                Map<String, Object> pRow = storedByKey.get(prereq);
                if (pRow != null && "weak".equals(pRow.get("status"))) {
                    prerequisiteWeak = true;
                    break;
                }
            }

            if (evidence > 0) {
                switch (status) {
                    case "weak" -> weakTopics.add(spec.name());
                    case "improving" -> improvingTopics.add(spec.name());
                    case "mastered" -> masteredTopics.add(spec.name());
                }
            }

            Map<String, Object> node = new LinkedHashMap<>();
            node.put("skillKey", spec.key());
            node.put("skillName", spec.name());
            node.put("domain", spec.domain());
            node.put("prerequisites", spec.prerequisites());
            node.put("prerequisiteBlocked", prerequisiteWeak);
            node.put("masteryScore", score);
            node.put("confidenceLevel", confidence);
            node.put("evidenceCount", evidence);
            node.put("accuracyPercent", attempts > 0 ? Math.round((correct * 1000.0) / attempts) / 10.0 : null);
            node.put("avgTimeSeconds", avgTime);
            node.put("difficultyLevel", difficulty);
            node.put("status", status);
            node.put("recurringMistakes", mistakes);
            node.put("nextReviewAt", nextReviewAt);
            node.put("resourceTitle", spec.defaultResourceTitle());
            node.put("resourceUrl", spec.defaultResourceUrl());
            skillNodes.add(node);
        }

        List<Map<String, Object>> domainSummaries = new ArrayList<>();
        double weightedScoreSum = 0.0;
        double coveredWeightSum = 0.0;
        int coveredDomains = 0;

        for (DomainSpec d : DOMAINS) {
            List<Map<String, Object>> nodesInDomain = skillNodes.stream()
                    .filter(n -> d.key().equals(n.get("domain")))
                    .toList();
            List<Map<String, Object>> evidenced = nodesInDomain.stream()
                    .filter(n -> ((Number) n.get("evidenceCount")).intValue() > 0)
                    .toList();
            int domainEvidence = evidenced.stream().mapToInt(n -> ((Number) n.get("evidenceCount")).intValue()).sum();
            Double domainScore = evidenced.isEmpty() ? null :
                    Math.round(evidenced.stream().mapToDouble(n -> ((Number) n.get("masteryScore")).doubleValue()).average().orElse(0.0) * 10.0) / 10.0;

            if (domainScore != null) {
                coveredDomains++;
                weightedScoreSum += domainScore * d.weight();
                coveredWeightSum += d.weight();
            }

            Map<String, Object> dm = new LinkedHashMap<>();
            dm.put("domain", d.key());
            dm.put("label", d.label());
            dm.put("weight", d.weight());
            dm.put("score", domainScore);
            dm.put("evidenceCount", domainEvidence);
            dm.put("confidenceLevel", confidenceForCount(domainEvidence));
            dm.put("coveredSkills", evidenced.size());
            dm.put("totalSkills", nodesInDomain.size());
            dm.put("status", domainScore == null ? "untested" : domainScore >= 75 ? "mastered" : domainScore >= 55 ? "improving" : "weak");
            domainSummaries.add(dm);
        }

        double coverageRatio = coveredDomains / (double) DOMAINS.size();
        double rawMastery = coveredWeightSum > 0.0 ? (weightedScoreSum / coveredWeightSum) : 0.0;
        double readinessScore;
        String overallConfidence;
        String confidenceReason;

        if (totalEvidence == 0) {
            readinessScore = 0.0;
            overallConfidence = "insufficient";
            confidenceReason = "No verified assessment, coding, resume, or mock interview evidence yet. Task completions alone do not certify concept mastery.";
        } else {
            double coverageMultiplier = Math.min(1.0, 0.40 + 0.60 * Math.sqrt(coverageRatio));
            readinessScore = Math.round(rawMastery * coverageMultiplier * 10.0) / 10.0;
            if (coveredDomains >= 6 && totalEvidence >= 15) {
                overallConfidence = "high";
                confidenceReason = "Backed by " + totalEvidence + " evidence checks across " + coveredDomains + "/12 placement domains.";
            } else if (coveredDomains >= 3 && totalEvidence >= 6) {
                overallConfidence = "moderate";
                confidenceReason = "Based on " + totalEvidence + " checks across " + coveredDomains + "/12 domains. Evaluate remaining core subjects for higher certainty.";
            } else {
                overallConfidence = "low";
                confidenceReason = "Preliminary estimate from " + totalEvidence + " check(s) in " + coveredDomains + "/12 domain(s). Complete diagnostic & practice checks to calibrate.";
            }
        }

        int dueRevisionCount = countDueRevisions(user.getId());
        Map<String, Object> nextAction = determineHighestImpactAction(user, skillNodes, totalEvidence, dueRevisionCount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("readinessScore", readinessScore);
        result.put("rawDomainMastery", Math.round(rawMastery * 10.0) / 10.0);
        result.put("coveragePercent", Math.round(coverageRatio * 1000.0) / 10.0);
        result.put("coveredDomains", coveredDomains);
        result.put("totalDomains", DOMAINS.size());
        result.put("totalEvidenceCount", totalEvidence);
        result.put("confidenceLevel", overallConfidence);
        result.put("confidenceReason", confidenceReason);
        result.put("domains", domainSummaries);
        result.put("skillGraph", skillNodes);
        result.put("weakTopics", weakTopics);
        result.put("improvingTopics", improvingTopics);
        result.put("masteredTopics", masteredTopics);
        result.put("recurringMistakes", new ArrayList<>(recurringMistakes));
        result.put("dueRevisionCount", dueRevisionCount);
        result.put("recommendedNextAction", nextAction);
        result.put("recentEvidence", loadRecentEvidence(user.getId(), 12));
        return result;
    }

    private Map<String, Object> determineHighestImpactAction(
            User user,
            List<Map<String, Object>> skillNodes,
            int totalEvidence,
            int dueRevisionCount
    ) {
        if (totalEvidence == 0) {
            return Map.of(
                    "type", "baseline_diagnostic",
                    "title", "Complete Baseline Diagnostic",
                    "reason", "Establish verified baseline competence across core topics before trusting readiness estimates.",
                    "route", "assessments",
                    "estimatedMinutes", 15,
                    "impactLabel", "Calibrates Readiness"
            );
        }

        Optional<Map<String, Object>> blockedPrereqWeak = skillNodes.stream()
                .filter(n -> "weak".equals(n.get("status")) && ((List<?>) n.get("prerequisites")).isEmpty())
                .min(Comparator.comparingDouble(n -> ((Number) n.get("masteryScore")).doubleValue()));
        if (blockedPrereqWeak.isPresent()) {
            Map<String, Object> n = blockedPrereqWeak.get();
            return Map.of(
                    "type", "weak_foundation",
                    "skillKey", n.get("skillKey"),
                    "title", "Reinforce " + n.get("skillName"),
                    "reason", "Foundation skill scored " + n.get("masteryScore") + "%. Strengthening it unlocks downstream topics.",
                    "route", "practice",
                    "estimatedMinutes", 20,
                    "impactLabel", "High-Leverage Fix"
            );
        }

        if (dueRevisionCount > 0) {
            return Map.of(
                    "type", "spaced_repetition",
                    "title", "Clear " + dueRevisionCount + " Due Revision Concept(s)",
                    "reason", "Spaced repetition prevents decay on previously practiced patterns.",
                    "route", "practice",
                    "estimatedMinutes", 10,
                    "impactLabel", "Retention Lock"
            );
        }

        Optional<Map<String, Object>> weakest = skillNodes.stream()
                .filter(n -> ((Number) n.get("evidenceCount")).intValue() > 0 && "weak".equals(n.get("status")))
                .min(Comparator.comparingDouble(n -> ((Number) n.get("masteryScore")).doubleValue()));
        if (weakest.isPresent()) {
            Map<String, Object> n = weakest.get();
            return Map.of(
                    "type", "weak_topic",
                    "skillKey", n.get("skillKey"),
                    "title", "Practice " + n.get("skillName"),
                    "reason", "Targeted drill at " + n.get("difficultyLevel") + " difficulty to raise mastery above 75%.",
                    "route", "practice",
                    "estimatedMinutes", 25,
                    "impactLabel", "Targeted Mastery"
            );
        }

        Optional<Map<String, Object>> nextUntested = skillNodes.stream()
                .filter(n -> ((Number) n.get("evidenceCount")).intValue() == 0)
                .findFirst();
        if (nextUntested.isPresent()) {
            Map<String, Object> n = nextUntested.get();
            return Map.of(
                    "type", "expand_coverage",
                    "skillKey", n.get("skillKey"),
                    "title", "Assess " + n.get("skillName"),
                    "reason", "Unverified domain. Adding evidence expands placement coverage and confidence.",
                    "route", "practice",
                    "estimatedMinutes", 15,
                    "impactLabel", "Expand Coverage"
            );
        }

        return Map.of(
                "type", "mock_interview",
                "title", "Run Timed Mock Interview",
                "reason", "Test mastery under live explanation & follow-up pressure.",
                "route", "interview",
                "estimatedMinutes", 20,
                "impactLabel", "Interview Readiness"
        );
    }

    public Map<String, Object> getRevisionQueue(User user) {
        Map<String, Map<String, Object>> storedByKey = loadStoredSkills(user.getId());
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        List<Map<String, Object>> overdue = new ArrayList<>();
        List<Map<String, Object>> due = new ArrayList<>();
        List<Map<String, Object>> reinforcement = new ArrayList<>();
        List<Map<String, Object>> recentlyMastered = new ArrayList<>();

        for (SkillSpec spec : SKILL_CATALOG) {
            Map<String, Object> row = storedByKey.get(spec.key());
            if (row == null || ((Number) row.get("evidenceCount")).intValue() == 0) continue;

            Map<String, Object> item = new LinkedHashMap<>(row);
            item.put("resourceTitle", spec.defaultResourceTitle());
            item.put("resourceUrl", spec.defaultResourceUrl());

            String status = String.valueOf(row.get("status"));
            int failures = ((Number) row.get("consecutiveFailures")).intValue();
            String nextReviewStr = (String) row.get("nextReviewAt");
            OffsetDateTime nextReview = nextReviewStr != null ? OffsetDateTime.parse(nextReviewStr) : null;

            if (nextReview != null && nextReview.isBefore(now.minusDays(1))) {
                item.put("queueBucket", "overdue");
                overdue.add(item);
            } else if (nextReview != null && !nextReview.isAfter(now)) {
                item.put("queueBucket", "due");
                due.add(item);
            } else if ("weak".equals(status) || failures > 0) {
                item.put("queueBucket", "reinforcement");
                reinforcement.add(item);
            } else if ("mastered".equals(status)) {
                item.put("queueBucket", "recently_mastered");
                recentlyMastered.add(item);
            }
        }

        List<Map<String, Object>> shortSession = new ArrayList<>();
        shortSession.addAll(overdue);
        shortSession.addAll(due);
        shortSession.addAll(reinforcement);
        if (shortSession.size() > 4) {
            shortSession = new ArrayList<>(shortSession.subList(0, 4));
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("overdue", overdue);
        res.put("due", due);
        res.put("reinforcement", reinforcement);
        res.put("recentlyMastered", recentlyMastered);
        res.put("dueTotal", overdue.size() + due.size());
        res.put("shortRevisionSession", Map.of(
                "estimatedMinutes", Math.max(5, shortSession.size() * 4),
                "items", shortSession
        ));
        return res;
    }

    public Map<String, Object> submitRevisionReview(User user, Map<String, Object> req) {
        String skillKey = req != null ? String.valueOf(req.getOrDefault("skillKey", "")).trim() : "";
        if (skillKey.isEmpty()) {
            throw new AppException("skillKey is required.", HttpStatus.BAD_REQUEST);
        }
        SkillSpec spec = findSpec(skillKey);
        int quality = req.get("quality") instanceof Number n ? n.intValue() : 4;
        quality = Math.max(0, Math.min(5, quality));
        boolean isCorrect = quality >= 3;
        double score = quality * 20.0;
        int timeSec = req.get("timeTakenSeconds") instanceof Number n ? Math.max(0, n.intValue()) : 90;
        String mistakeTag = req.get("mistakeTag") != null ? String.valueOf(req.get("mistakeTag")) : null;
        String notes = req.get("notes") != null ? String.valueOf(req.get("notes")) : "Spaced repetition review";

        Map<String, Map<String, Object>> stored = loadStoredSkills(user.getId());
        String difficulty = stored.containsKey(spec.key())
                ? String.valueOf(stored.get(spec.key()).get("difficultyLevel"))
                : "easy";

        recordEvidence(user.getId(), spec.key(), spec.domain(), "revision", null, isCorrect, score, difficulty, timeSec, mistakeTag, notes);
        Map<String, Map<String, Object>> updated = loadStoredSkills(user.getId());
        return Map.of(
                "skill", updated.getOrDefault(spec.key(), Map.of("skillKey", spec.key())),
                "overview", getIntelligenceOverview(user)
        );
    }

    public Map<String, Object> getAdaptivePracticeRecommendation(User user, String requestedSkillKey) {
        Map<String, Object> overview = getIntelligenceOverview(user);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> graph = (List<Map<String, Object>>) overview.get("skillGraph");

        Map<String, Object> targetNode = null;
        if (requestedSkillKey != null && !requestedSkillKey.isBlank()) {
            targetNode = graph.stream()
                    .filter(n -> requestedSkillKey.equals(n.get("skillKey")))
                    .findFirst()
                    .orElse(null);
        }
        if (targetNode == null) {
            targetNode = graph.stream()
                    .filter(n -> "weak".equals(n.get("status")))
                    .min(Comparator.comparingDouble(n -> ((Number) n.get("masteryScore")).doubleValue()))
                    .orElseGet(() -> graph.stream()
                            .filter(n -> "improving".equals(n.get("status")))
                            .findFirst()
                            .orElse(graph.get(0)));
        }

        String skillKey = String.valueOf(targetNode.get("skillKey"));
        String skillName = String.valueOf(targetNode.get("skillName"));
        String difficulty = String.valueOf(targetNode.get("difficultyLevel"));
        boolean aiGeneratedDrill = false;

        Map<String, Object> drill = new LinkedHashMap<>();
        drill.put("prompt", "Solve a " + difficulty + "-level problem focusing on " + skillName + ", and write out invariant checks and time/space complexity.");
        drill.put("focusChecklist", List.of(
                "Identify core invariant before coding",
                "Verify empty/null and boundary cases",
                "State time and space complexity trade-offs"
        ));

        if (aiService != null) {
            try {
                String llmPrompt = "Create ONE concise " + difficulty + "-level placement practice prompt for topic '" + skillName + "' " +
                        "for target role '" + (user.getTargetRole() != null ? user.getTargetRole() : "SDE") + "'. " +
                        "Return JSON only: {\"question\": \"...\", \"hint\": \"...\", \"expectedKeyPoint\": \"...\"}";
                String raw = aiService.completePrompt("You output compact JSON only.", llmPrompt);
                if (raw != null && raw.contains("{")) {
                    int s = raw.indexOf("{");
                    int e = raw.lastIndexOf("}");
                    if (e > s) {
                        Map<String, Object> parsed = JsonUtil.fromJson(raw.substring(s, e + 1), Map.class);
                        if (parsed != null && parsed.get("question") != null) {
                            drill.put("prompt", parsed.get("question"));
                            drill.put("hint", parsed.get("hint"));
                            drill.put("expectedKeyPoint", parsed.get("expectedKeyPoint"));
                            aiGeneratedDrill = true;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("skill", targetNode);
        out.put("recommendedDifficulty", difficulty);
        out.put("resource", Map.of(
                "title", targetNode.get("resourceTitle"),
                "url", targetNode.get("resourceUrl"),
                "provenance", "curated_reference"
        ));
        out.put("practiceDrill", drill);
        out.put("aiGenerated", aiGeneratedDrill);
        return out;
    }

    private int countDueRevisions(UUID userId) {
        try {
            Integer c = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM skill_mastery WHERE user_id = ? AND evidence_count > 0 AND next_review_at IS NOT NULL AND next_review_at <= NOW()",
                    Integer.class,
                    userId
            );
            return c != null ? c : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private List<Map<String, Object>> loadRecentEvidence(UUID userId, int limit) {
        try {
            return jdbcTemplate.query(
                    "SELECT id, skill_key, domain, source_type, is_correct, score, difficulty, time_taken_seconds, mistake_tag, created_at " +
                            "FROM skill_evidence_events WHERE user_id = ? ORDER BY created_at DESC LIMIT ?",
                    (rs, rowNum) -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", rs.getObject("id", UUID.class).toString());
                        m.put("skillKey", rs.getString("skill_key"));
                        m.put("domain", rs.getString("domain"));
                        m.put("sourceType", rs.getString("source_type"));
                        m.put("isCorrect", rs.getObject("is_correct"));
                        m.put("score", rs.getDouble("score"));
                        m.put("difficulty", rs.getString("difficulty"));
                        m.put("timeTakenSeconds", rs.getInt("time_taken_seconds"));
                        m.put("mistakeTag", rs.getString("mistake_tag"));
                        Timestamp c = rs.getTimestamp("created_at");
                        if (c != null) m.put("createdAt", c.toInstant().atOffset(ZoneOffset.UTC).toString());
                        return m;
                    },
                    userId, limit
            );
        } catch (Exception e) {
            return List.of();
        }
    }

    private Map<String, Map<String, Object>> loadStoredSkills(UUID userId) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        if (jdbcTemplate == null || userId == null) return map;
        try {
            jdbcTemplate.query(
                    "SELECT * FROM skill_mastery WHERE user_id = ?",
                    (ResultSet rs) -> {
                        String key = rs.getString("skill_key");
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("skillKey", key);
                        m.put("skillName", rs.getString("skill_name"));
                        m.put("domain", rs.getString("domain"));
                        m.put("masteryScore", Math.round(rs.getDouble("mastery_score") * 10.0) / 10.0);
                        m.put("confidenceLevel", rs.getString("confidence_level"));
                        m.put("evidenceCount", rs.getInt("evidence_count"));
                        m.put("correctCount", rs.getInt("correct_count"));
                        m.put("attemptCount", rs.getInt("attempt_count"));
                        m.put("avgTimeSeconds", rs.getInt("avg_time_seconds"));
                        m.put("difficultyLevel", rs.getString("difficulty_level"));
                        m.put("consecutiveFailures", rs.getInt("consecutive_failures"));
                        m.put("status", rs.getString("status"));
                        m.put("easeFactor", rs.getDouble("ease_factor"));
                        m.put("intervalDays", rs.getInt("interval_days"));
                        m.put("repetitions", rs.getInt("repetitions"));

                        List<String> mistakes = new ArrayList<>();
                        Array mArr = rs.getArray("recurring_mistakes");
                        if (mArr != null) {
                            Object arr = mArr.getArray();
                            if (arr instanceof String[] sArr) mistakes.addAll(Arrays.asList(sArr));
                        }
                        m.put("recurringMistakes", mistakes);

                        Timestamp nr = rs.getTimestamp("next_review_at");
                        m.put("nextReviewAt", nr != null ? nr.toInstant().atOffset(ZoneOffset.UTC).toString() : null);
                        Timestamp la = rs.getTimestamp("last_assessed_at");
                        m.put("lastAssessedAt", la != null ? la.toInstant().atOffset(ZoneOffset.UTC).toString() : null);
                        map.put(key, m);
                    },
                    userId
            );
        } catch (Exception e) {
            log.warn("[IntelligenceService] Failed loading stored skills: {}", e.getMessage());
        }
        return map;
    }
}
