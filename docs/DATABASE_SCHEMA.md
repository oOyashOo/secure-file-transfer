# SecureVault — Database Schema

Relational MySQL 8.x schema managed alongside Hibernate (`ddl-auto=update`) with a reference baseline script at [`src/main/resources/db/migration/V1__baseline_schema.sql`](file:///d:/SFT/secure-file-transfer/src/main/resources/db/migration/V1__baseline_schema.sql).

---

## Tables & Relationships (13 Entities)

1. **`users`**: Core identity (`username`, `email`, BCrypt `password`), `display_name`, `email_verified`, brute-force state (`failed_login_attempts`, `locked_until`), `two_factor_enabled`, AES-GCM encrypted `two_factor_secret` & `pending_two_factor_secret`.
2. **`folders`**: Hierarchical virtual folders per owner (`owner_id` -> `users.id`, optional self-referential `parent_id` -> `folders.id`, index `idx_folder_owner_parent`).
3. **`file_metadata`**: Encrypted file metadata (`original_filename`, unique `encrypted_filename`, `content_type`, `file_size`, `sha256_hash`, `key_version`, `wrapped_data_key`, `encryption_scheme`, `download_count`, `deleted`, `deleted_at`, `version_number`, `folder_id`), indexed by `(owner_id, uploaded_at)` and `(owner_id, deleted)`.
4. **`file_versions`**: Archived snapshots on file update/restore (`file_id`, `version_number`, snapshot `encrypted_filename`, `wrapped_data_key`, `key_version`, `sha256_hash`), indexed by `(file_id, version_number)`.
5. **`file_shares`**: Recipient share grants (`file_id`, `sender_id`, `recipient_id`, `permission` `DOWNLOAD|VIEW_ONLY`, `expires_at`, `max_downloads`, `download_count`, `revoked`, `expiry_notified`), indexed by `(recipient_id, revoked, expires_at)` and `(sender_id, revoked)`.
6. **`share_links`**: Tokenized public links storing SHA-256 `token_hash` (unique), optional BCrypt `password_hash`, `permission`, `expires_at`, `max_downloads`, `download_count`, `revoked`, `last_accessed_at`.
7. **`friend_requests`**: Friendship lifecycle (`sender_id`, `recipient_id`, `status` `PENDING|ACCEPTED|REJECTED`, unique pair `(sender_id, recipient_id)`).
8. **`notifications`**: User alerts (`recipient_id`, `type`, `message`, `is_read`, `created_at`), indexed by `(recipient_id, created_at)` and `(recipient_id, is_read)`.
9. **`security_activity_logs`**: Audit trail (`user_id`, `actor_email`, `action`, `details`, `status`, `ip_address`, nullable `file_id`, `created_at`), indexed by `(actor_email, created_at)` and `(file_id, created_at)`.
10. **`user_sessions`**: Active browser/API session registry (`session_id` unique, `user_id`, `ip_address`, `user_agent`, `last_accessed_at`, `revoked`).
11. **`two_factor_recovery_codes`**: BCrypt-hashed single-use backup codes (`user_id`, `code_hash`, `used`).
12. **`verification_tokens`**: Single-use expiring SHA-256 hashed tokens (`user_id`, `token_type` `EMAIL_VERIFICATION|PASSWORD_RESET`, `token_hash`, `expires_at`, `used`).
13. **`chunk_upload_sessions`**: Multi-chunk resumable ingestion metadata (`upload_id` unique, `owner_id`, `total_size`, `total_chunks`, `folder_id`, `completed`, `expires_at`).
