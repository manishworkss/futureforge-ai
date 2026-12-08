-- Assessment history tracking and AI observability telemetry

CREATE TABLE IF NOT EXISTS assessment_attempts (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                BIGINT       NOT NULL,
    domain                 VARCHAR(150) NOT NULL,
    score                  INT          NOT NULL,
    total_questions        INT          NOT NULL,
    percentage             DOUBLE       NOT NULL,
    coding_submitted_count INT          NOT NULL,
    assessment_context     TEXT,
    created_at             DATETIME(6)  NOT NULL,
    CONSTRAINT fk_assessment_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_assessment_user_created ON assessment_attempts (user_id, created_at);

CREATE TABLE IF NOT EXISTS ai_interaction_telemetry (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT,
    workflow       VARCHAR(60)  NOT NULL,
    prompt_version VARCHAR(40)  NOT NULL,
    model_name     VARCHAR(80),
    latency_ms     BIGINT       NOT NULL,
    success        BOOLEAN      NOT NULL,
    error_type     VARCHAR(100),
    created_at     DATETIME(6)  NOT NULL
);

CREATE INDEX idx_telemetry_workflow_created ON ai_interaction_telemetry (workflow, created_at);
CREATE INDEX idx_telemetry_created ON ai_interaction_telemetry (created_at);
