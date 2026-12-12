package com.placeprep.service;

import com.placeprep.model.ProgressStat;
import com.placeprep.model.User;
import com.placeprep.repository.ProgressRepository;
import com.placeprep.repository.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class ProgressService {

    private final ProgressRepository progressRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;
    private final IntelligenceService intelligenceService;

    @org.springframework.beans.factory.annotation.Autowired
    public ProgressService(
            ProgressRepository progressRepository,
            UserRepository userRepository,
            JdbcTemplate jdbcTemplate,
            @org.springframework.beans.factory.annotation.Autowired(required = false)
            @org.springframework.context.annotation.Lazy IntelligenceService intelligenceService
    ) {
        this.progressRepository = progressRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.intelligenceService = intelligenceService;
    }

    public ProgressService(ProgressRepository progressRepository, UserRepository userRepository, JdbcTemplate jdbcTemplate) {
        this(progressRepository, userRepository, jdbcTemplate, null);
    }

    public Map<String, Object> getSummary(User user) {
        Optional<ProgressStat> latestOpt = progressRepository.findLatestByUserId(user.getId());

        int streak = user.getCurrentStreak();
        double readiness = user.getReadinessScore();
        double consistency = user.getConsistencyScore();

        // Calculate completed tasks today
        Integer todayTasks = 0;
        try {
            todayTasks = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND status = 'completed' AND (completed_at::date = CURRENT_DATE OR scheduled_for = CURRENT_DATE)",
                    Integer.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        Integer totalCompletedTasks = 0;
        try {
            totalCompletedTasks = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND status = 'completed'",
                    Integer.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        Integer totalTasks = 0;
        try {
            totalTasks = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tasks WHERE user_id = ?",
                    Integer.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        Map<String, Object> intelligence = intelligenceService != null ? intelligenceService.getIntelligenceOverview(user) : null;
        int evidenceCount = intelligence != null && intelligence.get("totalEvidenceCount") instanceof Number n ? n.intValue() : 0;
        String confidenceLevel = intelligence != null ? String.valueOf(intelligence.getOrDefault("confidenceLevel", "insufficient")) : "insufficient";
        String confidenceReason = intelligence != null ? String.valueOf(intelligence.getOrDefault("confidenceReason", "Insufficient assessment data.")) : "";

        // Never inflate readiness from task counts alone when verified evidence is absent
        if (intelligence != null && evidenceCount > 0 && intelligence.get("readinessScore") instanceof Number num) {
            readiness = num.doubleValue();
            try {
                jdbcTemplate.update("UPDATE users SET readiness_score = ?, updated_at = NOW() WHERE id = ?", readiness, user.getId());
                user.setReadinessScore(readiness);
            } catch (Exception ignored) {}
        } else if (readiness <= 5.0) {
            try {
                Double avgAssessmentScore = jdbcTemplate.queryForObject(
                        "SELECT AVG(score) FROM assessment_sessions WHERE user_id = ? AND status = 'completed'",
                        Double.class,
                        user.getId()
                );
                if (avgAssessmentScore != null && avgAssessmentScore > 0.0) {
                    readiness = Math.round(avgAssessmentScore * 10.0) / 10.0;
                    jdbcTemplate.update("UPDATE users SET readiness_score = ?, updated_at = NOW() WHERE id = ?", readiness, user.getId());
                    user.setReadinessScore(readiness);
                } else {
                    readiness = 0.0;
                }
            } catch (Exception ignored) {
                readiness = 0.0;
            }
        }

        Double todayDailyLogsHours = 0.0;
        try {
            todayDailyLogsHours = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(hours_studied), 0) FROM daily_logs WHERE user_id = ? AND log_date = CURRENT_DATE",
                    Double.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        Integer todayPocketMins = 0;
        try {
            todayPocketMins = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at) = CURRENT_DATE",
                    Integer.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        double todayHours = (todayDailyLogsHours != null ? todayDailyLogsHours : 0.0)
                + ((todayPocketMins != null ? todayPocketMins : 0) / 60.0);

        Double allDailyLogsHours = 0.0;
        try {
            allDailyLogsHours = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(hours_studied), 0) FROM daily_logs WHERE user_id = ?",
                    Double.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        Integer allPocketMins = 0;
        try {
            allPocketMins = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed'",
                    Integer.class,
                    user.getId()
            );
        } catch (Exception ignored) {}

        double calculatedTotalHours = (allDailyLogsHours != null ? allDailyLogsHours : 0.0)
                + ((allPocketMins != null ? allPocketMins : 0) / 60.0);

        List<String> strongList = user.getStrongTopics() != null ? user.getStrongTopics() : List.of();
        List<String> weakList = user.getWeakAreas() != null ? user.getWeakAreas() : List.of();

        List<Map<String, Object>> topicStrength = new ArrayList<>();
        if (intelligence != null && intelligence.get("domains") instanceof List<?> domainList) {
            for (Object dObj : domainList) {
                if (dObj instanceof Map<?, ?> dm && dm.get("score") instanceof Number sc) {
                    topicStrength.add(Map.of(
                            "topic", String.valueOf(dm.get("label")),
                            "domain", String.valueOf(dm.get("domain")),
                            "strength", Math.round(sc.doubleValue()),
                            "evidenceCount", dm.get("evidenceCount"),
                            "confidenceLevel", dm.get("confidenceLevel")
                    ));
                }
            }
        }

        String coachCommand = evidenceCount == 0 && readiness <= 0.0
                ? "Complete your baseline diagnostic or solve a practice drill to calibrate readiness."
                : readiness >= 75
                ? "Strong verified readiness. Sharpen edge cases with timed mock interviews."
                : readiness >= 50
                ? "Steady progress. Reinforce weak topics and clear due spaced-repetition concepts."
                : "Focus on foundational accuracy before scaling difficulty.";

        // Compute 7-day weekly progress
        List<Map<String, Object>> weeklyProgress = new ArrayList<>();
        try {
            LocalDate today = LocalDate.now();
            for (int i = 6; i >= 0; i--) {
                LocalDate date = today.minusDays(i);
                String dayLetter = date.getDayOfWeek().name().substring(0, 1);
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND status = 'completed' AND (scheduled_for = ? OR completed_at::date = ?)",
                        Integer.class,
                        user.getId(),
                        java.sql.Date.valueOf(date),
                        java.sql.Date.valueOf(date)
                );
                Double hours = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(SUM(hours_studied), 0) FROM daily_logs WHERE user_id = ? AND log_date = ?",
                        Double.class,
                        user.getId(),
                        java.sql.Date.valueOf(date)
                );
                Integer pocketMins = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at) = ?",
                        Integer.class,
                        user.getId(),
                        java.sql.Date.valueOf(date)
                );
                double totalDayHours = (hours != null ? hours : 0.0) + ((pocketMins != null ? pocketMins : 0) / 60.0);
                weeklyProgress.add(Map.of(
                        "date", date.toString(),
                        "day", dayLetter,
                        "missions", count != null ? count : 0,
                        "hours", Math.round(totalDayHours * 10.0) / 10.0
                ));
            }
        } catch (Exception ex) {
            LocalDate today = LocalDate.now();
            for (int i = 6; i >= 0; i--) {
                LocalDate date = today.minusDays(i);
                weeklyProgress.add(Map.of(
                        "date", date.toString(),
                        "day", date.getDayOfWeek().name().substring(0, 1),
                        "missions", i == 0 ? (todayTasks != null ? todayTasks : 0) : 0,
                        "hours", 0.0
                ));
            }
        }

        double totalHoursVal = latestOpt.map(ProgressStat::getTotalHours)
                .filter(h -> h > 0)
                .orElse(Math.round(calculatedTotalHours * 10.0) / 10.0);
        int completedTasksVal = totalCompletedTasks != null ? totalCompletedTasks : 0;
        int totalTasksCount = totalTasks != null ? totalTasks : 0;
        double execRateVal = totalTasksCount > 0
                ? Math.round(((double) completedTasksVal / totalTasksCount) * 1000.0) / 10.0
                : latestOpt.map(ProgressStat::getExecutionRate).orElse(0.0);
        double consistencyVal = consistency;
        double readinessVal = readiness;

        @SuppressWarnings("unchecked")
        List<String> resolvedWeak = intelligence != null && intelligence.get("weakTopics") instanceof List<?> wt && !wt.isEmpty()
                ? (List<String>) wt : weakList;
        @SuppressWarnings("unchecked")
        List<String> resolvedStrong = intelligence != null && intelligence.get("masteredTopics") instanceof List<?> st && !st.isEmpty()
                ? (List<String>) st : strongList;

        Map<String, Object> coachProfile = new HashMap<>();
        coachProfile.put("solvedProblems", user.getSolvedProblems());
        coachProfile.put("weakTopics", resolvedWeak);
        coachProfile.put("strongTopics", resolvedStrong);
        coachProfile.put("averageTimePerProblem", user.getAverageTimePerProblem());
        coachProfile.put("consistencyScore", consistencyVal);
        coachProfile.put("streak", streak);
        coachProfile.put("readinessScore", readinessVal);
        coachProfile.put("confidenceLevel", confidenceLevel);
        coachProfile.put("confidenceReason", confidenceReason);
        coachProfile.put("evidenceCount", evidenceCount);
        coachProfile.put("failedAttempts", user.getFailedAttempts());
        coachProfile.put("mistakeCount", user.getMistakeCount());
        coachProfile.put("focusArea", !resolvedWeak.isEmpty() ? resolvedWeak.get(0) : "Baseline Calibration");
        coachProfile.put("trackedDays", 14);
        coachProfile.put("commandLine", coachCommand);
        coachProfile.put("lastRefreshedAt", OffsetDateTime.now(ZoneOffset.UTC).toString());

        Map<String, Object> summary = new HashMap<>();
        summary.put("streak", streak);
        summary.put("bonusStreak", latestOpt.map(ProgressStat::getBonusStreak).orElse(0));
        summary.put("consistencyScore", consistencyVal);
        summary.put("readinessScore", readinessVal);
        summary.put("executionRate", execRateVal);
        summary.put("focusScore", Math.round((readinessVal * 0.5) + (execRateVal * 0.5)));
        summary.put("disciplineIndex", Math.round((consistencyVal * 0.6) + (execRateVal * 0.4)));
        summary.put("totalHours", totalHoursVal);
        summary.put("totalHoursLogged", totalHoursVal);
        summary.put("tasksCompleted", completedTasksVal);
        summary.put("missionsCompleted", completedTasksVal);
        summary.put("coachCommand", coachCommand);
        summary.put("coachProfile", coachProfile);
        summary.put("topicStrength", topicStrength);
        summary.put("weeklyProgress", weeklyProgress);
        summary.put("confidenceLevel", confidenceLevel);
        summary.put("confidenceReason", confidenceReason);
        summary.put("evidenceCount", evidenceCount);
        if (intelligence != null) {
            summary.put("intelligence", intelligence);
        }
        summary.put("stat", Map.of(
                "id", latestOpt.map(p -> p.getId() != null ? p.getId().toString() : UUID.randomUUID().toString()).orElseGet(() -> UUID.randomUUID().toString()),
                "statDate", LocalDate.now().toString()
        ));
        summary.put("today", Map.of(
                "date", LocalDate.now().toString(),
                "tasksCompleted", todayTasks != null ? todayTasks : 0,
                "hoursLogged", Math.round(todayHours * 10.0) / 10.0
        ));

        return summary;
    }

    public List<ProgressStat> getHistory(User user, int days) {
        return progressRepository.findHistoryByUserId(user.getId(), Math.clamp(days, 1, 90));
    }

    public Map<String, Object> clearHistory(User user) {
        int deleted = progressRepository.clearHistory(user.getId());
        return Map.of("success", true, "deleted", deleted);
    }

    public void refreshProgressStats(UUID userId, String timezone) {
        ZoneId zone = ZoneId.of(timezone != null && !timezone.isBlank() ? timezone : "Asia/Calcutta");
        LocalDate today = LocalDate.now(zone);
        LocalDate last14Start = today.minusDays(13);
        LocalDate last30Start = today.minusDays(29);

        // 1. Task aggregates (last 14 days)
        Integer totalTasks = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND scheduled_for BETWEEN ? AND ?",
                Integer.class, userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today)
        );
        Integer completedTasks = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND status = 'completed' AND scheduled_for BETWEEN ? AND ?",
                Integer.class, userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today)
        );

        totalTasks = totalTasks != null ? totalTasks : 0;
        completedTasks = completedTasks != null ? completedTasks : 0;
        double executionRate = totalTasks > 0 ? Math.round(((double) completedTasks / totalTasks) * 10000.0) / 100.0 : 0.0;

        // 2. Daily log aggregates (last 14 days)
        Double totalHours = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(hours_studied), 0) FROM daily_logs WHERE user_id = ? AND log_date BETWEEN ? AND ?",
                Double.class, userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today)
        );
        Double avgProductivity = jdbcTemplate.queryForObject(
                "SELECT COALESCE(AVG(productivity_score), 0) FROM daily_logs WHERE user_id = ? AND log_date BETWEEN ? AND ?",
                Double.class, userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today)
        );
        totalHours = totalHours != null ? totalHours : 0.0;
        avgProductivity = avgProductivity != null ? avgProductivity : 0.0;

        // 3. Power pocket minutes (last 14 days)
        Integer totalPowerPocketMinutes = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at) BETWEEN ? AND ?",
                Integer.class, userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today)
        );
        totalPowerPocketMinutes = totalPowerPocketMinutes != null ? totalPowerPocketMinutes : 0;

        // 4. Activity dates (last 14 days)
        List<String> activeDates = jdbcTemplate.queryForList(
                """
                SELECT DISTINCT activity_date::TEXT FROM (
                    SELECT log_date AS activity_date FROM daily_logs WHERE user_id = ? AND log_date BETWEEN ? AND ?
                    UNION
                    SELECT scheduled_for AS activity_date FROM tasks WHERE user_id = ? AND status = 'completed' AND scheduled_for BETWEEN ? AND ?
                    UNION
                    SELECT DATE(started_at) AS activity_date FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at) BETWEEN ? AND ?
                ) act
                """,
                String.class,
                userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today),
                userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today),
                userId, java.sql.Date.valueOf(last14Start), java.sql.Date.valueOf(today)
        );

        int activeDays = activeDates.size();
        double consistencyScore = Math.round(((double) activeDays / 14.0) * 10000.0) / 100.0;

        // Compute streak
        Set<String> allActivityDates = new HashSet<>(jdbcTemplate.queryForList(
                """
                SELECT DISTINCT activity_date::TEXT FROM (
                    SELECT log_date AS activity_date FROM daily_logs WHERE user_id = ? AND log_date <= ?
                    UNION
                    SELECT scheduled_for AS activity_date FROM tasks WHERE user_id = ? AND status = 'completed' AND scheduled_for <= ?
                    UNION
                    SELECT DATE(started_at) AS activity_date FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at) <= ?
                ) act
                """,
                String.class,
                userId, java.sql.Date.valueOf(today),
                userId, java.sql.Date.valueOf(today),
                userId, java.sql.Date.valueOf(today)
        ));

        int streak = 0;
        LocalDate cursor = today;
        while (allActivityDates.contains(cursor.toString())) {
            streak++;
            cursor = cursor.minusDays(1);
        }

        double powerPocketBoost = Math.min(100.0, Math.round(((double) totalPowerPocketMinutes / 180.0) * 10000.0) / 100.0);
        double readinessScore = Math.round(
                (executionRate * 0.4) + (consistencyScore * 0.25) + (avgProductivity * 0.2) + (powerPocketBoost * 0.15)
        );

        // DSA aggregates
        Integer solvedProblems = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND category = 'DSA' AND status = 'completed'",
                Integer.class, userId
        );
        solvedProblems = solvedProblems != null ? solvedProblems : 0;

        Double avgTimeDsa = jdbcTemplate.queryForObject(
                "SELECT COALESCE(AVG(GREATEST(COALESCE(NULLIF(actual_minutes, 0), estimated_minutes), estimated_minutes)), 0) FROM tasks WHERE user_id = ? AND category = 'DSA' AND status = 'completed'",
                Double.class, userId
        );
        double averageTimePerProblem = avgTimeDsa != null ? Math.round(avgTimeDsa * 100.0) / 100.0 : 0.0;

        Integer skippedDsa = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE user_id = ? AND category = 'DSA' AND status = 'skipped'",
                Integer.class, userId
        );
        int failedAttempts = skippedDsa != null ? skippedDsa : 0;

        ProgressStat stat = new ProgressStat();
        stat.setUserId(userId);
        stat.setStatDate(today);
        stat.setStreak(streak);
        stat.setBonusStreak(0);
        stat.setConsistencyScore(consistencyScore);
        stat.setReadinessScore(readinessScore);
        stat.setExecutionRate(executionRate);
        stat.setTotalHours(Math.round((totalHours + (totalPowerPocketMinutes / 60.0)) * 100.0) / 100.0);
        stat.setTasksCompleted(completedTasks);
        stat.setPowerPocketMinutes(totalPowerPocketMinutes);

        Map<String, Object> meta = new HashMap<>();
        meta.put("avgProductivity", avgProductivity);
        meta.put("today", Map.of("date", today.toString(), "tasksCompleted", completedTasks, "hoursLogged", totalHours));
        stat.setMetadata(meta);

        progressRepository.upsertProgressStat(stat);

        // Update user row
        jdbcTemplate.update(
                """
                UPDATE users SET
                    current_streak = ?,
                    consistency_score = ?,
                    readiness_score = ?,
                    solved_problems = ?,
                    average_time_per_problem = ?,
                    failed_attempts = ?,
                    updated_at = NOW()
                WHERE id = ?
                """,
                streak, consistencyScore, readinessScore, solvedProblems, averageTimePerProblem, failedAttempts, userId
        );
    }
}
