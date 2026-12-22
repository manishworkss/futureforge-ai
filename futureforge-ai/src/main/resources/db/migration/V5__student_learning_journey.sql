-- Complete Student Learning Journey schema (domain-independent, supports technical & non-technical tracks)

CREATE TABLE IF NOT EXISTS journey_initial_assessments (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id            BIGINT      NOT NULL UNIQUE,
    status             VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS',
    total_score        INT                  DEFAULT 0,
    max_score          INT         NOT NULL DEFAULT 30,
    beginner_score     INT                  DEFAULT 0,
    intermediate_score INT                  DEFAULT 0,
    advanced_score     INT                  DEFAULT 0,
    assigned_level     VARCHAR(20),
    questions_json     TEXT    NOT NULL,
    answers_json       TEXT,
    analysis_json      TEXT,
    time_taken_seconds INT                  DEFAULT 0,
    started_at         DATETIME(6) NOT NULL,
    submitted_at       DATETIME(6),
    CONSTRAINT fk_jia_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS journey_selected_domains (
    id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                   BIGINT       NOT NULL UNIQUE,
    domain_name               VARCHAR(160) NOT NULL,
    is_custom                 BOOLEAN      NOT NULL DEFAULT FALSE,
    description               TEXT,
    compatibility_score       INT                   DEFAULT 0,
    compatibility_explanation TEXT,
    required_skills_json      TEXT,
    matching_skills_json      TEXT,
    missing_skills_json       TEXT,
    career_opportunities_json TEXT,
    estimated_duration        VARCHAR(80),
    recommended_start_level   VARCHAR(30),
    recommendation_reason     TEXT,
    selected_at               DATETIME(6)  NOT NULL,
    CONSTRAINT fk_jsd_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS journey_domain_options (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id              BIGINT      NOT NULL,
    recommendations_json TEXT    NOT NULL,
    created_at           DATETIME(6) NOT NULL,
    CONSTRAINT fk_jdo_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_jdo_user_created ON journey_domain_options (user_id, created_at);

CREATE TABLE IF NOT EXISTS journey_roadmaps (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                BIGINT       NOT NULL,
    domain_name            VARCHAR(160) NOT NULL,
    current_level          VARCHAR(30)  NOT NULL,
    target_level           VARCHAR(30)  NOT NULL,
    total_steps            INT          NOT NULL,
    estimated_duration     VARCHAR(80),
    skills_to_acquire_json TEXT,
    final_objectives_json  TEXT,
    status                 VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    created_at             DATETIME(6)  NOT NULL,
    updated_at             DATETIME(6)  NOT NULL,
    CONSTRAINT fk_jrm_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_jrm_user_created ON journey_roadmaps (user_id, created_at);

CREATE TABLE IF NOT EXISTS journey_roadmap_steps (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    roadmap_id            BIGINT       NOT NULL,
    step_number           INT          NOT NULL,
    title                 VARCHAR(200) NOT NULL,
    objective             TEXT,
    prerequisites         TEXT,
    expected_outcomes     TEXT,
    estimated_time        VARCHAR(80),
    learning_content_json TEXT,
    practice_json         TEXT,
    resources_json        TEXT,
    status                VARCHAR(30)  NOT NULL DEFAULT 'LOCKED',
    best_score_pct        INT                   DEFAULT 0,
    attempts_count        INT          NOT NULL DEFAULT 0,
    active_questions_json TEXT,
    active_started_at     DATETIME(6),
    completed_at          DATETIME(6),
    CONSTRAINT fk_jrs_roadmap FOREIGN KEY (roadmap_id) REFERENCES journey_roadmaps (id) ON DELETE CASCADE,
    CONSTRAINT uq_jrs_roadmap_step UNIQUE (roadmap_id, step_number)
);

CREATE INDEX idx_jrs_roadmap_step ON journey_roadmap_steps (roadmap_id, step_number);

CREATE TABLE IF NOT EXISTS journey_step_attempts (
    id                           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                      BIGINT      NOT NULL,
    roadmap_step_id              BIGINT      NOT NULL,
    attempt_number               INT         NOT NULL,
    difficulty_level             VARCHAR(30) NOT NULL,
    questions_json               TEXT    NOT NULL,
    answers_json                 TEXT,
    score_pct                    INT         NOT NULL,
    passed                       BOOLEAN     NOT NULL,
    time_taken_seconds           INT         NOT NULL DEFAULT 0,
    weak_areas_json              TEXT,
    ai_feedback                  TEXT,
    revision_recommendations_json TEXT,
    submitted_at                 DATETIME(6) NOT NULL,
    CONSTRAINT fk_jsa_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_jsa_step FOREIGN KEY (roadmap_step_id) REFERENCES journey_roadmap_steps (id) ON DELETE CASCADE
);

CREATE INDEX idx_jsa_step_attempt ON journey_step_attempts (roadmap_step_id, attempt_number);
CREATE INDEX idx_jsa_user_submitted ON journey_step_attempts (user_id, submitted_at);

CREATE TABLE IF NOT EXISTS journey_final_exams (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id               BIGINT      NOT NULL,
    roadmap_id            BIGINT      NOT NULL,
    tier                  VARCHAR(20) NOT NULL,
    status                VARCHAR(30) NOT NULL DEFAULT 'LOCKED',
    attempts_used         INT         NOT NULL DEFAULT 0,
    max_attempts          INT         NOT NULL,
    pass_threshold        INT         NOT NULL,
    passed                BOOLEAN     NOT NULL DEFAULT FALSE,
    best_score_pct        INT         NOT NULL DEFAULT 0,
    active_questions_json TEXT,
    active_started_at     DATETIME(6),
    passed_at             DATETIME(6),
    updated_at            DATETIME(6) NOT NULL,
    CONSTRAINT fk_jfe_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_jfe_roadmap FOREIGN KEY (roadmap_id) REFERENCES journey_roadmaps (id) ON DELETE CASCADE,
    CONSTRAINT uq_jfe_user_roadmap_tier UNIQUE (user_id, roadmap_id, tier)
);

CREATE TABLE IF NOT EXISTS journey_final_exam_attempts (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    final_exam_id      BIGINT      NOT NULL,
    user_id            BIGINT      NOT NULL,
    attempt_number     INT         NOT NULL,
    questions_json     TEXT    NOT NULL,
    answers_json       TEXT,
    score_pct          INT         NOT NULL,
    passed             BOOLEAN     NOT NULL,
    time_taken_seconds INT         NOT NULL DEFAULT 0,
    weak_areas_json    TEXT,
    ai_feedback        TEXT,
    submitted_at       DATETIME(6) NOT NULL,
    CONSTRAINT fk_jfea_exam FOREIGN KEY (final_exam_id) REFERENCES journey_final_exams (id) ON DELETE CASCADE,
    CONSTRAINT fk_jfea_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_jfea_exam_attempt ON journey_final_exam_attempts (final_exam_id, attempt_number);

CREATE TABLE IF NOT EXISTS journey_certificates (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT       NOT NULL,
    roadmap_id          BIGINT       NOT NULL UNIQUE,
    certificate_code    VARCHAR(64)  NOT NULL UNIQUE,
    student_name        VARCHAR(120) NOT NULL,
    domain_name         VARCHAR(160) NOT NULL,
    certification_title VARCHAR(200) NOT NULL,
    achievement_level   VARCHAR(40)  NOT NULL,
    competencies_json   TEXT         NOT NULL,
    verification_url    VARCHAR(255) NOT NULL,
    signature_hash      VARCHAR(128) NOT NULL,
    issued_at           DATETIME(6)  NOT NULL,
    CONSTRAINT fk_jcert_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_jcert_roadmap FOREIGN KEY (roadmap_id) REFERENCES journey_roadmaps (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS journey_skill_reports (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT      NOT NULL,
    roadmap_id     BIGINT      NOT NULL UNIQUE,
    certificate_id BIGINT      NOT NULL UNIQUE,
    report_json    TEXT    NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    CONSTRAINT fk_jsr_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_jsr_roadmap FOREIGN KEY (roadmap_id) REFERENCES journey_roadmaps (id) ON DELETE CASCADE,
    CONSTRAINT fk_jsr_cert FOREIGN KEY (certificate_id) REFERENCES journey_certificates (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS journey_student_consents (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT      NOT NULL UNIQUE,
    share_with_hr BOOLEAN     NOT NULL DEFAULT FALSE,
    consented_at  DATETIME(6),
    updated_at    DATETIME(6) NOT NULL,
    CONSTRAINT fk_jsc_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS journey_candidate_matches (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_user_id     BIGINT      NOT NULL,
    recruiter_id        BIGINT      NOT NULL,
    certificate_id      BIGINT      NOT NULL,
    match_score         INT         NOT NULL DEFAULT 0,
    matched_skills_json TEXT,
    status              VARCHAR(30) NOT NULL DEFAULT 'MATCHED',
    created_at          DATETIME(6) NOT NULL,
    updated_at          DATETIME(6) NOT NULL,
    CONSTRAINT fk_jcm_student FOREIGN KEY (student_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_jcm_recruiter FOREIGN KEY (recruiter_id) REFERENCES recruiter_profiles (id) ON DELETE CASCADE,
    CONSTRAINT fk_jcm_cert FOREIGN KEY (certificate_id) REFERENCES journey_certificates (id) ON DELETE CASCADE,
    CONSTRAINT uq_jcm_student_recruiter UNIQUE (student_user_id, recruiter_id)
);

CREATE TABLE IF NOT EXISTS journey_interview_invitations (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    candidate_match_id BIGINT       NOT NULL,
    student_user_id    BIGINT       NOT NULL,
    recruiter_id       BIGINT       NOT NULL,
    role_title         VARCHAR(150) NOT NULL,
    scheduled_at       VARCHAR(60)  NOT NULL,
    interview_mode     VARCHAR(80)  NOT NULL,
    message            VARCHAR(500)          DEFAULT '',
    status             VARCHAR(30)  NOT NULL DEFAULT 'INVITED',
    created_at         DATETIME(6)  NOT NULL,
    CONSTRAINT fk_jii_match FOREIGN KEY (candidate_match_id) REFERENCES journey_candidate_matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_jii_student FOREIGN KEY (student_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_jii_recruiter FOREIGN KEY (recruiter_id) REFERENCES recruiter_profiles (id) ON DELETE CASCADE
);

CREATE INDEX idx_jii_student ON journey_interview_invitations (student_user_id, created_at);
CREATE INDEX idx_jii_recruiter ON journey_interview_invitations (recruiter_id, created_at);
