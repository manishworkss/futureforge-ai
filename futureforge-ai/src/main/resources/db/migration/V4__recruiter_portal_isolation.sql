-- Isolated Recruiter Portal schema (zero shared tables with student profiles/roadmaps/chats)

ALTER TABLE users MODIFY COLUMN role VARCHAR(20) NOT NULL;

CREATE TABLE IF NOT EXISTS recruiter_profiles (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL UNIQUE,
    company_name    VARCHAR(150) NOT NULL DEFAULT '',
    designation     VARCHAR(120) NOT NULL DEFAULT '',
    company_website VARCHAR(255)          DEFAULT '',
    company_size    VARCHAR(50)           DEFAULT '',
    location        VARCHAR(120)          DEFAULT '',
    hiring_domains  VARCHAR(500)          DEFAULT '',
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    CONSTRAINT fk_recruiter_profile_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS recruiter_jobs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    recruiter_id    BIGINT       NOT NULL,
    title           VARCHAR(150) NOT NULL,
    domain          VARCHAR(120) NOT NULL,
    location        VARCHAR(120) NOT NULL,
    employment_type VARCHAR(50)  NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'OPEN',
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT fk_recruiter_job_owner FOREIGN KEY (recruiter_id) REFERENCES recruiter_profiles (id) ON DELETE CASCADE
);

CREATE INDEX idx_recruiter_jobs_owner ON recruiter_jobs (recruiter_id, created_at);

CREATE TABLE IF NOT EXISTS recruiter_interviews (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    recruiter_id    BIGINT       NOT NULL,
    candidate_name  VARCHAR(120) NOT NULL,
    candidate_email VARCHAR(150) NOT NULL,
    target_role     VARCHAR(150) NOT NULL,
    scheduled_at    VARCHAR(60)  NOT NULL,
    interview_mode  VARCHAR(80)  NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'SCHEDULED',
    notes           VARCHAR(500)          DEFAULT '',
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT fk_recruiter_interview_owner FOREIGN KEY (recruiter_id) REFERENCES recruiter_profiles (id) ON DELETE CASCADE
);

CREATE INDEX idx_recruiter_interviews_owner ON recruiter_interviews (recruiter_id, created_at);
