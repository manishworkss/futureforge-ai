-- Enterprise security hardening: token_version, hashed OTP width, revoked_tokens store

ALTER TABLE users
    ADD COLUMN token_version INT NOT NULL DEFAULT 0;

ALTER TABLE otp_verifications
    MODIFY COLUMN otp VARCHAR(128) NOT NULL;

CREATE TABLE IF NOT EXISTS revoked_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    jti        VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_revoked_jti UNIQUE (jti)
);

CREATE INDEX idx_revoked_expires ON revoked_tokens (expires_at);
