package com.placeprep.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Idempotent forward schema initializer for PlacePrep 3.0 tables and indexes.
 * Safe against both fresh test databases and populated production Supabase schemas.
 */
@Component
@Order(1)
public class PlacePrepSchemaMigration {

    private static final Logger log = LoggerFactory.getLogger(PlacePrepSchemaMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public PlacePrepSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public static List<String> getDdlStatements() {
        return List.of(
                """
                CREATE TABLE IF NOT EXISTS skill_mastery (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    skill_key VARCHAR(80) NOT NULL,
                    skill_name VARCHAR(120) NOT NULL,
                    domain VARCHAR(40) NOT NULL,
                    prerequisite_keys TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
                    mastery_score DOUBLE PRECISION NOT NULL DEFAULT 0,
                    confidence_level VARCHAR(20) NOT NULL DEFAULT 'insufficient',
                    evidence_count INT NOT NULL DEFAULT 0,
                    correct_count INT NOT NULL DEFAULT 0,
                    attempt_count INT NOT NULL DEFAULT 0,
                    avg_time_seconds INT NOT NULL DEFAULT 0,
                    difficulty_level VARCHAR(20) NOT NULL DEFAULT 'easy',
                    consecutive_failures INT NOT NULL DEFAULT 0,
                    recurring_mistakes TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
                    status VARCHAR(20) NOT NULL DEFAULT 'untested',
                    last_assessed_at TIMESTAMPTZ,
                    next_review_at TIMESTAMPTZ,
                    ease_factor DOUBLE PRECISION NOT NULL DEFAULT 2.5,
                    interval_days INT NOT NULL DEFAULT 1,
                    repetitions INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    UNIQUE (user_id, skill_key)
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_skill_mastery_user_domain ON skill_mastery(user_id, domain)",
                "CREATE INDEX IF NOT EXISTS idx_skill_mastery_user_review ON skill_mastery(user_id, next_review_at)",
                """
                CREATE TABLE IF NOT EXISTS skill_evidence_events (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    skill_key VARCHAR(80) NOT NULL,
                    domain VARCHAR(40) NOT NULL,
                    source_type VARCHAR(30) NOT NULL,
                    source_id UUID,
                    is_correct BOOLEAN,
                    score DOUBLE PRECISION NOT NULL DEFAULT 0,
                    difficulty VARCHAR(20) NOT NULL DEFAULT 'medium',
                    time_taken_seconds INT NOT NULL DEFAULT 0,
                    mistake_tag VARCHAR(120),
                    notes TEXT,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_skill_evidence_user_time ON skill_evidence_events(user_id, created_at DESC)",
                "CREATE INDEX IF NOT EXISTS idx_skill_evidence_user_skill ON skill_evidence_events(user_id, skill_key, created_at DESC)",
                """
                CREATE TABLE IF NOT EXISTS job_applications (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    company_name VARCHAR(140) NOT NULL,
                    position VARCHAR(140) NOT NULL,
                    company_slug VARCHAR(80),
                    stage VARCHAR(30) NOT NULL DEFAULT 'saved',
                    applied_date DATE,
                    next_interview_at TIMESTAMPTZ,
                    salary_ctc VARCHAR(80),
                    location VARCHAR(120),
                    job_url TEXT,
                    resume_id UUID REFERENCES resumes(id) ON DELETE SET NULL,
                    notes TEXT,
                    reminder_at TIMESTAMPTZ,
                    outcome_notes TEXT,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_job_applications_user_stage ON job_applications(user_id, stage, updated_at DESC)",
                """
                CREATE TABLE IF NOT EXISTS project_evaluations (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    project_title VARCHAR(160) NOT NULL,
                    tech_stack TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
                    description TEXT NOT NULL,
                    repo_url TEXT,
                    depth_score INT NOT NULL DEFAULT 0,
                    impact_score INT NOT NULL DEFAULT 0,
                    overall_score INT NOT NULL DEFAULT 0,
                    missing_depth JSONB NOT NULL DEFAULT '[]'::jsonb,
                    suggested_bullets JSONB NOT NULL DEFAULT '[]'::jsonb,
                    interview_questions JSONB NOT NULL DEFAULT '[]'::jsonb,
                    summary TEXT,
                    ai_generated BOOLEAN NOT NULL DEFAULT TRUE,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_project_evals_user_time ON project_evaluations(user_id, created_at DESC)",
                """
                CREATE TABLE IF NOT EXISTS interview_sessions (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    mode VARCHAR(30) NOT NULL,
                    target_role VARCHAR(120),
                    company_name VARCHAR(120),
                    focus_topic VARCHAR(120),
                    status VARCHAR(20) NOT NULL DEFAULT 'active',
                    current_question_index INT NOT NULL DEFAULT 0,
                    overall_score DOUBLE PRECISION,
                    technical_score DOUBLE PRECISION,
                    clarity_score DOUBLE PRECISION,
                    structure_score DOUBLE PRECISION,
                    communication_score DOUBLE PRECISION,
                    approach_score DOUBLE PRECISION,
                    recurring_weaknesses JSONB NOT NULL DEFAULT '[]'::jsonb,
                    actionable_feedback JSONB NOT NULL DEFAULT '[]'::jsonb,
                    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    completed_at TIMESTAMPTZ
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_interview_sessions_user ON interview_sessions(user_id, started_at DESC)",
                """
                CREATE TABLE IF NOT EXISTS interview_turns (
                    id UUID PRIMARY KEY,
                    session_id UUID NOT NULL REFERENCES interview_sessions(id) ON DELETE CASCADE,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    turn_index INT NOT NULL,
                    question_type VARCHAR(30) NOT NULL DEFAULT 'primary',
                    skill_key VARCHAR(80),
                    prompt TEXT NOT NULL,
                    expected_concepts TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
                    user_answer TEXT,
                    speech_metrics JSONB,
                    evaluation JSONB,
                    score DOUBLE PRECISION,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    answered_at TIMESTAMPTZ
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_interview_turns_session ON interview_turns(session_id, turn_index)",
                """
                CREATE TABLE IF NOT EXISTS study_commitments (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
                    daily_goal_minutes INT NOT NULL DEFAULT 60,
                    preferred_window VARCHAR(40) NOT NULL DEFAULT 'evening',
                    intention_if_then TEXT,
                    focus_preset VARCHAR(30) NOT NULL DEFAULT 'pomodoro_25',
                    custom_focus_minutes INT NOT NULL DEFAULT 35,
                    active_recovery_plan JSONB,
                    last_active_date DATE,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS weekly_reflections (
                    id UUID PRIMARY KEY,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    week_start DATE NOT NULL,
                    wins TEXT,
                    blockers TEXT,
                    adjustment_plan TEXT,
                    confidence_rating INT NOT NULL DEFAULT 3,
                    hours_completed DOUBLE PRECISION NOT NULL DEFAULT 0,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    UNIQUE (user_id, week_start)
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_weekly_reflections_user_week ON weekly_reflections(user_id, week_start DESC)",
                """
                CREATE TABLE IF NOT EXISTS oauth_clients (
                    client_id VARCHAR(255) PRIMARY KEY,
                    client_name VARCHAR(255),
                    redirect_uris TEXT[] NOT NULL,
                    grant_types TEXT[] NOT NULL DEFAULT ARRAY['authorization_code','refresh_token']::TEXT[],
                    response_types TEXT[] NOT NULL DEFAULT ARRAY['code']::TEXT[],
                    token_endpoint_auth_method VARCHAR(64) NOT NULL DEFAULT 'none',
                    scope TEXT,
                    client_uri TEXT,
                    logo_uri TEXT,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS oauth_refresh_tokens (
                    id UUID PRIMARY KEY,
                    token_hash CHAR(64) NOT NULL UNIQUE,
                    access_token_id UUID REFERENCES oauth_access_tokens(id) ON DELETE CASCADE,
                    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    client_id VARCHAR(255) NOT NULL,
                    resource TEXT NOT NULL,
                    scopes TEXT[] NOT NULL,
                    expires_at TIMESTAMPTZ NOT NULL,
                    rotated_at TIMESTAMPTZ,
                    revoked_at TIMESTAMPTZ,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_oauth_refresh_expiry ON oauth_refresh_tokens(expires_at)",
                "CREATE INDEX IF NOT EXISTS idx_oauth_refresh_user ON oauth_refresh_tokens(user_id)",
                "ALTER TABLE oauth_authorization_transactions ADD COLUMN IF NOT EXISTS csrf_token_hash CHAR(64)"
        );
    }

    @PostConstruct
    public void migrate() {
        for (String ddl : getDdlStatements()) {
            try {
                jdbcTemplate.execute(ddl);
            } catch (Exception e) {
                log.warn("[PlacePrepSchemaMigration] Migration statement warning: {}", e.getMessage());
            }
        }
    }
}
