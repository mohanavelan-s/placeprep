package com.placeprep.service;

import com.placeprep.exception.AppException;
import com.placeprep.model.PowerPocketSession;
import com.placeprep.model.Task;
import com.placeprep.model.User;
import com.placeprep.repository.PowerPocketRepository;
import com.placeprep.repository.TaskRepository;
import com.placeprep.util.JsonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class BehavioralService {

    private final JdbcTemplate jdbcTemplate;
    private final TaskRepository taskRepository;
    private final PowerPocketRepository powerPocketRepository;
    private final IntelligenceService intelligenceService;

    @Autowired
    public BehavioralService(
            JdbcTemplate jdbcTemplate,
            TaskRepository taskRepository,
            PowerPocketRepository powerPocketRepository,
            @Lazy IntelligenceService intelligenceService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.taskRepository = taskRepository;
        this.powerPocketRepository = powerPocketRepository;
        this.intelligenceService = intelligenceService;
    }

    public Map<String, Object> getBehavioralState(User user) {
        ZoneId zone = ZoneId.of(user.getTimezone() != null && !user.getTimezone().isBlank() ? user.getTimezone() : "Asia/Calcutta");
        LocalDate today = LocalDate.now(zone);

        Map<String, Object> commitment = loadOrInitCommitment(user.getId());
        int dailyGoalMinutes = ((Number) commitment.getOrDefault("dailyGoalMinutes", 60)).intValue();

        Integer todayFocusMinutes = 0;
        try {
            todayFocusMinutes = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at AT TIME ZONE 'UTC') = ?",
                    Integer.class, user.getId(), Date.valueOf(today)
            );
        } catch (Exception ignored) {}

        Integer weeklyFocusMinutes = 0;
        try {
            weeklyFocusMinutes = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at AT TIME ZONE 'UTC') >= ?",
                    Integer.class, user.getId(), Date.valueOf(today.minusDays(6))
            );
        } catch (Exception ignored) {}

        LocalDate lastActiveDate = findLastActivityDate(user.getId());
        long daysMissed = lastActiveDate != null ? Math.max(0, ChronoUnit.DAYS.between(lastActiveDate, today) - 1) : 0;
        Map<String, Object> recoveryPrompt = buildRecoveryPrompt(daysMissed, dailyGoalMinutes, commitment);

        List<PowerPocketSession> recentFocus = powerPocketRepository.listSessions(user.getId(), null, null, 8);
        List<Map<String, Object>> reflections = listReflections(user, 6);

        int weeklyGoalMinutes = dailyGoalMinutes * 5;
        int wMins = weeklyFocusMinutes != null ? weeklyFocusMinutes : 0;
        double goalGradientPercent = weeklyGoalMinutes > 0
                ? Math.min(100.0, Math.round((wMins * 1000.0) / weeklyGoalMinutes) / 10.0)
                : 0.0;

        String milestoneMsg = goalGradientPercent >= 100.0
                ? "Weekly commitment target met. Lock retention with one short revision check."
                : "You are " + Math.max(0, weeklyGoalMinutes - wMins) + " focused minutes away from this week's steady-habit milestone.";

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("commitment", commitment);
        out.put("todayFocusMinutes", todayFocusMinutes != null ? todayFocusMinutes : 0);
        out.put("weeklyFocusMinutes", wMins);
        out.put("weeklyGoalMinutes", weeklyGoalMinutes);
        out.put("goalGradientPercent", goalGradientPercent);
        out.put("milestoneMessage", milestoneMsg);
        out.put("daysSinceLastActivity", daysMissed);
        out.put("recoveryNeeded", daysMissed >= 2);
        out.put("recoveryPrompt", recoveryPrompt);
        out.put("focusPresets", List.of(
                Map.of("key", "pomodoro_25", "label", "Pomodoro Focus", "workMinutes", 25, "breakMinutes", 5),
                Map.of("key", "deep_50", "label", "Deep Work", "workMinutes", 50, "breakMinutes", 10),
                Map.of("key", "revision_15", "label", "Quick Revision", "workMinutes", 15, "breakMinutes", 3),
                Map.of("key", "custom", "label", "Custom Timer", "workMinutes", commitment.get("customFocusMinutes"), "breakMinutes", 5)
        ));
        out.put("recentFocusSessions", recentFocus);
        out.put("reflections", reflections);
        return out;
    }

    public Map<String, Object> updateCommitment(User user, Map<String, Object> req) {
        int dailyGoal = req.get("dailyGoalMinutes") instanceof Number n ? Math.max(15, Math.min(360, n.intValue())) : 60;
        String window = req.get("preferredWindow") != null ? String.valueOf(req.get("preferredWindow")).trim() : "evening";
        String intention = req.get("intentionIfThen") != null ? String.valueOf(req.get("intentionIfThen")).trim() : "";
        String preset = req.get("focusPreset") != null ? String.valueOf(req.get("focusPreset")).trim() : "pomodoro_25";
        int customMins = req.get("customFocusMinutes") instanceof Number n ? Math.max(10, Math.min(180, n.intValue())) : 35;

        jdbcTemplate.update("""
            INSERT INTO study_commitments (
                id, user_id, daily_goal_minutes, preferred_window, intention_if_then, focus_preset, custom_focus_minutes, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
            ON CONFLICT (user_id) DO UPDATE SET
                daily_goal_minutes = EXCLUDED.daily_goal_minutes,
                preferred_window = EXCLUDED.preferred_window,
                intention_if_then = EXCLUDED.intention_if_then,
                focus_preset = EXCLUDED.focus_preset,
                custom_focus_minutes = EXCLUDED.custom_focus_minutes,
                updated_at = NOW()
        """, UUID.randomUUID(), user.getId(), dailyGoal, window, intention, preset, customMins);

        return getBehavioralState(user);
    }

    public Map<String, Object> acceptRecoveryPlan(User user) {
        ZoneId zone = ZoneId.of(user.getTimezone() != null && !user.getTimezone().isBlank() ? user.getTimezone() : "Asia/Calcutta");
        LocalDate today = LocalDate.now(zone);
        Map<String, Object> commitment = loadOrInitCommitment(user.getId());
        int baseGoal = ((Number) commitment.getOrDefault("dailyGoalMinutes", 60)).intValue();
        int gentleMinutes = Math.max(15, Math.min(25, baseGoal / 2));

        String weakFocus = (user.getWeakAreas() != null && !user.getWeakAreas().isEmpty())
                ? user.getWeakAreas().get(0)
                : "Core Pattern Warm-up";

        Task restartTask = new Task();
        restartTask.setUserId(user.getId());
        restartTask.setTitle("15-Min Restart: " + weakFocus + " Recall");
        restartTask.setDescription("Gentle recovery session after a break — review 1 pattern and solve 1 light question without rushing. Your historical progress remains intact.");
        restartTask.setCategory("DSA");
        restartTask.setPriority("high");
        restartTask.setDifficulty(2);
        restartTask.setEstimatedMinutes(gentleMinutes);
        restartTask.setScheduledFor(today);
        restartTask.setAiGenerated(false);
        taskRepository.createTask(restartTask);

        Map<String, Object> recovery = Map.of(
                "acceptedAt", OffsetDateTime.now(ZoneOffset.UTC).toString(),
                "todayTargetMinutes", gentleMinutes,
                "focus", weakFocus
        );
        jdbcTemplate.update(
                "UPDATE study_commitments SET active_recovery_plan = ?::jsonb, updated_at = NOW() WHERE user_id = ?",
                JsonUtil.toJson(recovery), user.getId()
        );

        return getBehavioralState(user);
    }

    public Map<String, Object> saveWeeklyReflection(User user, Map<String, Object> req) {
        ZoneId zone = ZoneId.of(user.getTimezone() != null && !user.getTimezone().isBlank() ? user.getTimezone() : "Asia/Calcutta");
        LocalDate weekStart = LocalDate.now(zone).with(DayOfWeek.MONDAY);
        String wins = req.get("wins") != null ? String.valueOf(req.get("wins")).trim() : "";
        String blockers = req.get("blockers") != null ? String.valueOf(req.get("blockers")).trim() : "";
        String adjustment = req.get("adjustmentPlan") != null ? String.valueOf(req.get("adjustmentPlan")).trim() : "";
        int rating = req.get("confidenceRating") instanceof Number n ? Math.max(1, Math.min(5, n.intValue())) : 3;

        Double hours = 0.0;
        try {
            Double dlHours = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(hours_studied), 0) FROM daily_logs WHERE user_id = ? AND log_date >= ?",
                    Double.class, user.getId(), Date.valueOf(weekStart)
            );
            Integer ppMins = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(duration_minutes), 0) FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed' AND DATE(started_at) >= ?",
                    Integer.class, user.getId(), Date.valueOf(weekStart)
            );
            hours = Math.round(((dlHours != null ? dlHours : 0.0) + ((ppMins != null ? ppMins : 0) / 60.0)) * 10.0) / 10.0;
        } catch (Exception ignored) {}

        jdbcTemplate.update("""
            INSERT INTO weekly_reflections (id, user_id, week_start, wins, blockers, adjustment_plan, confidence_rating, hours_completed, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())
            ON CONFLICT (user_id, week_start) DO UPDATE SET
                wins = EXCLUDED.wins,
                blockers = EXCLUDED.blockers,
                adjustment_plan = EXCLUDED.adjustment_plan,
                confidence_rating = EXCLUDED.confidence_rating,
                hours_completed = EXCLUDED.hours_completed
        """, UUID.randomUUID(), user.getId(), Date.valueOf(weekStart), wins, blockers, adjustment, rating, hours);

        return getBehavioralState(user);
    }

    private List<Map<String, Object>> listReflections(User user, int limit) {
        return jdbcTemplate.query(
                "SELECT * FROM weekly_reflections WHERE user_id = ? ORDER BY week_start DESC LIMIT ?",
                (rs, rowNum) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getObject("id", UUID.class).toString());
                    m.put("weekStart", rs.getDate("week_start").toLocalDate().toString());
                    m.put("wins", rs.getString("wins"));
                    m.put("blockers", rs.getString("blockers"));
                    m.put("adjustmentPlan", rs.getString("adjustment_plan"));
                    m.put("confidenceRating", rs.getInt("confidence_rating"));
                    m.put("hoursCompleted", rs.getDouble("hours_completed"));
                    return m;
                },
                user.getId(), limit
        );
    }

    private Map<String, Object> loadOrInitCommitment(UUID userId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM study_commitments WHERE user_id = ?", userId
        );
        if (rows.isEmpty()) {
            jdbcTemplate.update(
                    "INSERT INTO study_commitments (id, user_id) VALUES (?, ?) ON CONFLICT (user_id) DO NOTHING",
                    UUID.randomUUID(), userId
            );
            rows = jdbcTemplate.queryForList("SELECT * FROM study_commitments WHERE user_id = ?", userId);
        }
        Map<String, Object> r = rows.get(0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dailyGoalMinutes", r.getOrDefault("daily_goal_minutes", 60));
        out.put("preferredWindow", r.getOrDefault("preferred_window", "evening"));
        out.put("intentionIfThen", r.getOrDefault("intention_if_then", ""));
        out.put("focusPreset", r.getOrDefault("focus_preset", "pomodoro_25"));
        out.put("customFocusMinutes", r.getOrDefault("custom_focus_minutes", 35));
        return out;
    }

    private LocalDate findLastActivityDate(UUID userId) {
        try {
            Date maxDate = jdbcTemplate.queryForObject("""
                SELECT MAX(dt) FROM (
                    SELECT MAX(completed_at::date) AS dt FROM tasks WHERE user_id = ? AND status = 'completed'
                    UNION ALL
                    SELECT MAX(log_date) AS dt FROM daily_logs WHERE user_id = ?
                    UNION ALL
                    SELECT MAX(DATE(started_at)) AS dt FROM power_pocket_sessions WHERE user_id = ? AND status = 'completed'
                ) sub
            """, Date.class, userId, userId, userId);
            return maxDate != null ? maxDate.toLocalDate() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> buildRecoveryPrompt(long daysMissed, int dailyGoalMinutes, Map<String, Object> commitment) {
        if (daysMissed < 2) {
            return null;
        }
        int gentleMinutes = Math.max(15, Math.min(25, dailyGoalMinutes / 2));
        return Map.of(
                "headline", "Welcome back — resume at a sustainable pace",
                "message", "You took " + daysMissed + " day(s) away. Your previous mastery and completed work are preserved. Start with one " + gentleMinutes + "-minute restart block today instead of catching up all at once.",
                "recommendedMinutes", gentleMinutes,
                "ctaLabel", "Start " + gentleMinutes + "-Min Restart"
        );
    }
}
