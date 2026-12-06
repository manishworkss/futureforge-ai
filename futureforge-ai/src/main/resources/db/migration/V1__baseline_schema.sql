-- Baseline schema aligned with JPA entities (MySQL 8.x)

CREATE TABLE IF NOT EXISTS users (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name      VARCHAR(100) NOT NULL,
    email          VARCHAR(150) NOT NULL UNIQUE,
    password_hash  VARCHAR(255),
    provider       VARCHAR(20)  NOT NULL,
    provider_id    VARCHAR(150),
    email_verified BOOLEAN      NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    is_active      BOOLEAN      NOT NULL,
    created_at     DATETIME(6),
    updated_at     DATETIME(6)
);

CREATE TABLE IF NOT EXISTS USER_PROFILES (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT NOT NULL UNIQUE,
    semester       INT,
    education      VARCHAR(255),
    skills_json    TEXT,
    interests_json TEXT,
    career_goal    VARCHAR(255),
    bio            TEXT,
    linkedin_url   VARCHAR(255),
    github_url     VARCHAR(255),
    leetcode_url   VARCHAR(255),
    portfolio_url  VARCHAR(255),
    created_at     DATETIME(6),
    updated_at     DATETIME(6),
    CONSTRAINT fk_profile_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS domain_recommendations (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT NOT NULL,
    ai_response_json TEXT   NOT NULL,
    created_at       DATETIME(6),
    CONSTRAINT fk_domain_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS career_analyses (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT NOT NULL,
    analysis_input   TEXT,
    analysis_result  TEXT,
    career_fit_score VARCHAR(50),
    strengths        TEXT,
    weaknesses       TEXT,
    recommendations  TEXT,
    created_at       DATETIME(6),
    CONSTRAINT fk_analysis_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS roadmaps (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT       NOT NULL,
    title            VARCHAR(200) NOT NULL,
    target_role      VARCHAR(100),
    difficulty_level VARCHAR(20),
    estimated_weeks  INT,
    description      TEXT,
    status           VARCHAR(20),
    created_at       DATETIME(6),
    updated_at       DATETIME(6),
    CONSTRAINT fk_roadmap_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS roadmap_milestones (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    roadmap_id   BIGINT       NOT NULL,
    week_number  INT          NOT NULL,
    title        VARCHAR(200) NOT NULL,
    description  TEXT,
    resources    TEXT,
    is_completed BOOLEAN,
    sort_order   INT,
    CONSTRAINT fk_milestone_roadmap FOREIGN KEY (roadmap_id) REFERENCES roadmaps (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS chat_sessions (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    title      VARCHAR(255) NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS chat_messages (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    session_id BIGINT,
    role       VARCHAR(10) NOT NULL,
    content    TEXT        NOT NULL,
    created_at DATETIME(6),
    CONSTRAINT fk_msg_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_session FOREIGN KEY (session_id) REFERENCES chat_sessions (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS otp_verifications (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    email           VARCHAR(150) NOT NULL,
    otp             VARCHAR(10)  NOT NULL,
    expires_at      DATETIME(6)  NOT NULL,
    failed_attempts INT          NOT NULL,
    created_at      DATETIME(6)
);

CREATE TABLE IF NOT EXISTS auth_audit_logs (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_email VARCHAR(150) NOT NULL,
    action     VARCHAR(50)  NOT NULL,
    ip_address VARCHAR(50),
    timestamp  DATETIME(6)  NOT NULL
);

CREATE TABLE IF NOT EXISTS user_feedback (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    rating     INT         NOT NULL,
    comments   TEXT,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_feedback_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
