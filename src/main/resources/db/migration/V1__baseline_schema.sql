-- SecureVault Baseline Relational Schema (MySQL 8.x)
-- Matches JPA/Hibernate entity definitions & performance indexes.
-- Provided as reference/Flyway baseline for clean environments; Hibernate ddl-auto=update
-- preserves live production-like databases during incremental upgrades.

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    display_name VARCHAR(120) NULL,
    email_verified BIT(1) NOT NULL DEFAULT b'1',
    failed_login_attempts INT NOT NULL DEFAULT 0,
    locked_until DATETIME(6) NULL,
    two_factor_enabled BIT(1) NOT NULL DEFAULT b'0',
    two_factor_secret VARCHAR(512) NULL,
    pending_two_factor_secret VARCHAR(512) NULL,
    auth_provider VARCHAR(32) NULL DEFAULT 'LOCAL',
    google_sub VARCHAR(128) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_google_sub (google_sub)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS folders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(120) NOT NULL,
    owner_id BIGINT NOT NULL,
    parent_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_folder_owner_parent (owner_id, parent_id),
    CONSTRAINT fk_folder_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_folder_parent FOREIGN KEY (parent_id) REFERENCES folders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS file_metadata (
    id BIGINT NOT NULL AUTO_INCREMENT,
    original_filename VARCHAR(255) NOT NULL,
    encrypted_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256_hash VARCHAR(64) NULL,
    key_version VARCHAR(255) NOT NULL DEFAULT 'v1',
    wrapped_data_key VARCHAR(512) NULL,
    encryption_scheme VARCHAR(50) NOT NULL DEFAULT 'LEGACY_AES256_GCM',
    download_count BIGINT NOT NULL DEFAULT 0,
    deleted BIT(1) NOT NULL DEFAULT b'0',
    deleted_at DATETIME(6) NULL,
    version_number INT NOT NULL DEFAULT 1,
    uploaded_at DATETIME(6) NOT NULL,
    owner_id BIGINT NOT NULL,
    folder_id BIGINT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_file_encrypted_filename (encrypted_filename),
    KEY idx_file_owner_uploaded (owner_id, uploaded_at),
    KEY idx_file_owner_deleted (owner_id, deleted),
    CONSTRAINT fk_file_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_file_folder FOREIGN KEY (folder_id) REFERENCES folders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS file_versions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    file_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    encrypted_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256_hash VARCHAR(64) NULL,
    key_version VARCHAR(255) NOT NULL,
    wrapped_data_key VARCHAR(512) NULL,
    encryption_scheme VARCHAR(50) NULL,
    archived_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_file_version_file (file_id, version_number),
    CONSTRAINT fk_file_version_file FOREIGN KEY (file_id) REFERENCES file_metadata (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS file_shares (
    id BIGINT NOT NULL AUTO_INCREMENT,
    file_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    recipient_id BIGINT NOT NULL,
    shared_at DATETIME(6) NOT NULL,
    revoked BIT(1) NOT NULL DEFAULT b'0',
    expires_at DATETIME(6) NULL,
    permission VARCHAR(20) NOT NULL DEFAULT 'DOWNLOAD',
    max_downloads INT NULL,
    download_count INT NOT NULL DEFAULT 0,
    expiry_notified BIT(1) NOT NULL DEFAULT b'0',
    PRIMARY KEY (id),
    KEY idx_share_recipient_active (recipient_id, revoked, expires_at),
    KEY idx_share_sender_active (sender_id, revoked),
    CONSTRAINT fk_share_file FOREIGN KEY (file_id) REFERENCES file_metadata (id),
    CONSTRAINT fk_share_sender FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT fk_share_recipient FOREIGN KEY (recipient_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS share_links (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL,
    file_id BIGINT NOT NULL,
    owner_id BIGINT NOT NULL,
    permission VARCHAR(20) NOT NULL DEFAULT 'DOWNLOAD',
    password_hash VARCHAR(120) NULL,
    expires_at DATETIME(6) NULL,
    max_downloads INT NULL,
    download_count INT NOT NULL DEFAULT 0,
    revoked BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    last_accessed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY idx_share_link_token_hash (token_hash),
    KEY idx_share_link_owner (owner_id, revoked),
    CONSTRAINT fk_share_link_file FOREIGN KEY (file_id) REFERENCES file_metadata (id),
    CONSTRAINT fk_share_link_owner FOREIGN KEY (owner_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS friend_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sender_id BIGINT NOT NULL,
    recipient_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_friend_request_pair (sender_id, recipient_id),
    CONSTRAINT fk_friend_sender FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT fk_friend_recipient FOREIGN KEY (recipient_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    type VARCHAR(60) NOT NULL,
    message VARCHAR(500) NOT NULL,
    is_read BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notifications_recipient_created (recipient_id, created_at),
    KEY idx_notifications_recipient_read (recipient_id, is_read),
    CONSTRAINT fk_notif_recipient FOREIGN KEY (recipient_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS security_activity_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NULL,
    actor_email VARCHAR(150) NOT NULL,
    action VARCHAR(80) NOT NULL,
    details VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL,
    ip_address VARCHAR(100) NULL,
    file_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_sec_log_actor_created (actor_email, created_at),
    KEY idx_sec_log_file_created (file_id, created_at),
    CONSTRAINT fk_sec_log_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id VARCHAR(128) NOT NULL,
    user_id BIGINT NOT NULL,
    ip_address VARCHAR(100) NULL,
    user_agent VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    last_accessed_at DATETIME(6) NOT NULL,
    revoked BIT(1) NOT NULL DEFAULT b'0',
    PRIMARY KEY (id),
    UNIQUE KEY idx_user_session_id (session_id),
    KEY idx_user_session_user_revoked (user_id, revoked),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS two_factor_recovery_codes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    code_hash VARCHAR(120) NOT NULL,
    used BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_recovery_user_used (user_id, used),
    CONSTRAINT fk_recovery_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS verification_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_type VARCHAR(30) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY idx_vtoken_hash (token_hash),
    KEY idx_vtoken_user_type (user_id, token_type),
    CONSTRAINT fk_vtoken_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chunk_upload_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    upload_id VARCHAR(64) NOT NULL,
    owner_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    total_size BIGINT NOT NULL,
    total_chunks INT NOT NULL,
    folder_id BIGINT NULL,
    completed BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY idx_chunk_upload_id (upload_id),
    KEY idx_chunk_expires (expires_at),
    CONSTRAINT fk_chunk_owner FOREIGN KEY (owner_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
