# SecureVault — Complete Codebase Audit

**Audit Date:** 2026-12-13  
**Project:** SecureVault (`secure-file-transfer`)  
**Stack:** Java 25, Spring Boot 4.1.2, Spring Security, Spring Data JPA / Hibernate 7.4, MySQL 8, Maven, Vanilla HTML/CSS/JS  
**Git Checkpoint Tag:** `baseline-audit`

---

## 1. Existing Architecture Map

### Java Package Structure
- **Root (`com.yashsomani.secure_file_transfer`)**
  - `SecureFileTransferApplication`, `SecurityConfig`
  - `User`, `FileMetadata`, `EncryptionResult`, `FileEncryptionService`
  - Controllers still in root: `FriendController`, `NotificationController`, `SecurityLogController`, `StorageAnalyticsController`, `TwoFactorController`
- **`controller/`**: `AuthMeController`, `DecryptController` (deprecated 410), `DownloadController`, `FileController`, `FileDeleteController`, `FileShareController`, `HelloController`, `LoginController`, `RegisterController`, `UploadController`
- **`service/`**: `FileService`, `FileShareService`, `FileValidationService`, `FriendService`, `NotificationService`, `SecurityLogService`, `StorageAnalyticsService`, `TotpService`, `UserService`
- **`repository/`**: `FileRepository`, `FileShareRepository`, `FriendRequestRepository`, `NotificationRepository`, `SecurityLogRepository`, `UserRepository`
- **`entity/`**: `AppNotification`, `FileShare`, `FriendRequest`, `SecurityActivityLog`
- **`dto/`**: `FileShareResponse`, `FriendRequestResponse`, `NotificationResponse`, `RegistrationRequest`, `SecurityLogResponse`, `StorageAnalyticsResponse`, `StorageCategoryBreakdown`, `UserSummaryResponse`
- **`security/`**: `FileSystemKeyStorageProvider`, `KeyStorageProvider`, `UserDetailsServiceImpl`, `UserPrincipal`
- **`exception/`**: `GlobalExceptionHandler` (RFC 9457 `ProblemDetail`), `ShareExpiredException`

### Existing Frontend (`src/main/resources/static/`)
- `index.html` (placeholder text only: `"Hello Secure File Transfer"`!)
- `login.html` (password + 2-step TOTP OTP)
- `register.html` (form-urlencoded registration)
- `upload.html` (main SPA workspace: Dashboard, Storage Analytics, My Files, Shared With Me, Shared By Me, Upload & Share, Security Center w/ 2FA, Activity Log, File Preview modal, Notification bell + SSE stream)
- `friends.html` (standalone community page with duplicate sidebar/CSS/notification JS)
- `style.css` (dark emerald SaaS theme)

### Existing Tests (`src/test/java/`)
- `SecureFileTransferApplicationTests` (context load)
- `FileEncryptionFlowTest` (AES-256-GCM encrypt + stream decrypt)
- `FileSystemKeyStorageProviderTest` (key registry & persistence)
- `FileValidationServiceTest` (magic-byte & filename safety)
- `FileShareExpiryTest` (share presets, past rejection, expiry blocking)
- `TotpServiceTest` (RFC 6238 TOTP)
- `StorageAnalyticsServiceTest` (usage, breakdown, share counts)

---

## 2. Implemented vs. Missing Features

### Already Working
- Registration & BCrypt authentication (`UserDetailsServiceImpl`, `AuthenticationManager`, `HttpSessionSecurityContextRepository`)
- AES-256-GCM file encryption (`v1`/`v2` keys via `FileSystemKeyStorageProvider`, 12-byte random nonce, 128-bit GCM tag)
- Magic-byte & filename safety upload validation (`FileValidationService`)
- File upload, list, delete, owned/shared download, inline file preview (PDF, images, text)
- Expiring file shares (`NONE`, `1H`, `24H`, `7D`, `CUSTOM`), instant revocation
- Friend requests (`send`, `accept`, `reject`, `cancel`, `remove`, `search`)
- Real-time notifications (REST + SSE `/api/notifications/stream`)
- TOTP 2FA setup/enable/disable and login challenge
- Security activity logging & basic storage analytics

### Missing or Partially Implemented
1. **Authentication & Session Security**: No login rate limiting / temporary account lockout; no password change, profile management, password reset, email verification, active session tracking, or "logout all sessions"; 2FA lacks QR code rendering, encrypted secret storage, and recovery codes.
2. **Cryptography**: Uses global shared key (`v2`) rather than per-file DEK envelope encryption (`DEK` + `KEK` wrapping) and has no key rotation mechanism.
3. **File Management**: No chunked/resumable uploads, multi-file upload queue with progress, file search/sort/filter/pagination, bulk delete/download, folders, file versioning, or trash/recovery.
4. **File Sharing**: No friends-only selector or multi-recipient sharing, no shareable token links, no QR code sharing, no password-protected links, no download limits / one-time download, no view-only vs download permission, no scheduled expired-share cleanup, and `ShareExpiredException` is unused.
5. **Notifications & Audit Logs**: Missing pagination, several notification types (`FILE_SHARE_EXPIRED`, `FILE_DOWNLOADED`, `LOGIN_SECURITY_ALERT`, `PASSWORD_CHANGED`), and log retention cleanup.
6. **Analytics**: Loads all `FileMetadata` rows into JVM memory instead of using SQL `SUM`/`COUNT` aggregate queries; lacks download counts, trends, and top-accessed files.
7. **Deployment & DevOps**: No `Dockerfile`, `docker-compose.yml`, `.env.example`, prod profile, or GitHub Actions CI.

---

## 3. Security Weaknesses Identified

| Severity | Finding | Location | Remediation |
|---|---|---|---|
| **High** | **Plaintext DB credentials committed in `application.properties`** (`spring.datasource.password`) | `src/main/resources/application.properties` | Externalize to env vars / `application-local.yml` (gitignored) with safe placeholders. |
| **High** | **Streaming GCM decryption writes plaintext before verifying tag / SHA-256** — `decryptFileToStream` streams chunks to HTTP response before `cipher.doFinal()` verifies the GCM auth tag. | `FileEncryptionService.decryptFileToStream`, `DownloadController` | Decrypt & verify GCM tag + SHA-256 to a temp file (or verified buffer) *before* writing bytes to the HTTP response, then delete temp file in `finally`. |
| **High** | **TOTP secrets stored in plaintext** in `users.two_factor_secret` & `pending_two_factor_secret`. | `User.java`, `TwoFactorController.java` | Encrypt TOTP secrets at rest with AES-256-GCM using a server-managed key, and hash recovery codes with BCrypt. |
| **Medium** | **Untrusted `X-Forwarded-For` header** parsed directly for client IP logging. | `SecurityLogService.resolveClientIp` | Only trust `X-Forwarded-For` when `app.security.trust-proxy-headers=true`. |
| **Medium** | **Missing `@PreAuthorize` on several service methods** and inconsistent root vs `controller/` package placement. | `FriendService`, `NotificationService`, root controllers | Consolidate controllers into `controller/`, enforce `@PreAuthorize` consistently, and return proper `404`/`403` exceptions. |
| **Medium** | **No login brute-force protection** (unlimited password attempts). | `LoginController` | Add per-email/IP rate limiting and temporary account lockout with security alerts. |
| **Low** | **`index.html` is a stub** (`Hello Secure File Transfer`) instead of redirecting/landing cleanly. | `static/index.html` | Replace with professional landing / redirect to workspace or login. |
| **Low** | **`upload.html` uses native `alert()`/`confirm()`** and `friends.html` duplicates sidebar/notifications. | `static/upload.html`, `static/friends.html` | Redesign unified enterprise UI with custom confirmation dialogs, toasts, and consistent navigation. |

---

## 4. Performance & Database Findings

1. **Analytics & listing memory**: `FileController.getMyFiles` and `StorageAnalyticsService` load all entity rows without pagination or SQL aggregate queries (`COUNT`, `SUM`).
2. **N+1 / lazy queries**: `FileShare` and `FriendRequest` queries benefit from `JOIN FETCH` and composite indexes (`(owner_id, uploaded_at)`, `(recipient_id, revoked, expires_at)`, `(sender_id, revoked)`).
3. **Unbounded notifications/logs**: Notification and log tables need pagination and retention pruning.
4. **No chunked upload**: Uploading 500 MB in a single request lacks resumability and progress tracking.

---

## 5. Execution Roadmap

- **Phase 2–3**: Clean package structure (`controller/`), externalized secrets, `download` GCM+SHA-256 verification before streaming, trusted-proxy IP check, rate limiting & account lockout, profile, password change, password reset, email verification, active sessions, encrypted TOTP secrets + recovery codes + QR code.
- **Phase 4**: Per-file DEK Envelope Encryption (`AES-256-GCM` + wrapped DEK via `KEK`) with `v1`/`v2` backward compatibility and safe key rotation.
- **Phase 5**: Chunked resumable uploads, multi-file upload queue, search/sort/filter/pagination, bulk delete & ZIP download, folders, file versioning, soft-delete trash/recovery.
- **Phase 6–8**: Friends-based & multi-recipient sharing, secure token share links (password, expiry, download limits, one-time, view-only, QR code), complete notification types + pagination, SQL-aggregated analytics + download trends, security audit logs + retention, optional ClamAV scanning hook + scheduled cleanup.
- **Phase 9–12**: Enterprise UI/UX redesign, comprehensive unit/integration/security tests, Dockerfile + Compose + GitHub Actions CI + full `docs/` & `README.md`.


---

## 6. Post-Implementation Resolution Status

All High and Medium audit findings from Sections 2–4 have been resolved in code:
- **Credentials & Config:** Removed plaintext DB secrets from tracked properties; added `application-local.yml.example`, `application-prod.properties`, `.env.example`, `Dockerfile`, `docker-compose.yml`, and `.github/workflows/ci.yml`.
- **Package Structure:** Moved all root controllers into `controller/`; extracted delivery pipeline into `VerifiedFileDeliveryService`.
- **Authentication & 2FA:** Added login rate limiting (`429`), lockout (`423`), AES-256-GCM encrypted TOTP secrets (`ENC:v1:`), ZXing SVG QR codes, BCrypt recovery codes, session tracking (`SessionTrackingFilter`), profile updates, password changes, verification tokens, and password reset endpoints.
- **Cryptography:** Upgraded uploads/versions/chunks to per-file DEK `ENVELOPE_AES256_GCM` with KEK wrapping (`kek-v1..N`), non-destructive key rotation, and pre-streaming GCM + SHA-256 verification while keeping `v1`/`v2` files readable.
- **File Management & Sharing:** Added folders, file versioning/restore, trash soft-delete/recovery, search/sort/filter/pagination, bulk delete/ZIP download, chunked uploads, friends-only & batch shares, `VIEW_ONLY`/`DOWNLOAD` permissions, `maxDownloads`, QR public share links (`/api/share-links/public/{token}`), and `MaintenanceScheduler`.
- **UI & Verification:** Rebuilt `index.html`, `login.html`, `register.html`, `share-link.html`, `upload.html`, `friends.html`, and `style.css` without `alert()`/`confirm()`; verified backend + MockMvc security suite (`SecurityAndIntegrationWebTest`) + fixed `LazyInitializationException` on friend lookups with `@EntityGraph`.
