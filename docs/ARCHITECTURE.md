# SecureVault — System Architecture

SecureVault is a modular monolithic Spring Boot web application designed for authenticated, envelope-encrypted file management and access-controlled sharing.

---

## 1. Technology Stack

- **Runtime:** Java 25 (Maven Wrapper `./mvnw` / `mvnw.cmd`)
- **Backend Framework:** Spring Boot 4.1.2 (`spring-boot-starter-webmvc`, `spring-boot-starter-security`, `spring-boot-starter-data-jpa`, `jakarta.validation` / Hibernate Validator 9)
- **Database:** MySQL 8.x (InnoDB, UTC timestamps)
- **Cryptography:** Standard JCA AES-256-GCM (`SunJCE`), SHA-256 integrity hashing, BCrypt password & recovery code hashing, RFC 6238 HMAC-SHA1 TOTP
- **QR Generation:** Google ZXing Core `3.5.3` (headless SVG generation, no AWT dependency)
- **Frontend:** Vanilla HTML5, CSS3 (`style.css`), ES2022 JavaScript (`index.html`, `login.html`, `register.html`, `upload.html`, `friends.html`, `share-link.html`)

---

## 2. Layered Package Design (`com.yashsomani.secure_file_transfer`)

```text
controller/      HTTP transport, Bean Validation, Multipart & StreamingResponseBody endpoints
  ├── AccountController, AuthMeController, LoginController, RegisterController, TwoFactorController
  ├── UploadController, ChunkUploadController, FileController, DownloadController, FileDeleteController
  ├── FolderController, FileShareController, ShareLinkController
  ├── FriendController, NotificationController, SecurityLogController, KeyManagementController, StorageAnalyticsController
service/         Transactional business logic, @PreAuthorize ownership guards, scheduling
repository/      Spring Data JPA repositories, aggregate queries, @EntityGraph fetch plans
entity/ + root   JPA domain models (User, FileMetadata, Folder, FileVersion, FileShare, ShareLink, ...)
dto/             API request/response projections (no JPA entities serialized directly)
security/        UserDetailsServiceImpl, UserPrincipal, KeyStorageProvider, FileSystemKeyStorageProvider, SessionTrackingFilter
exception/       GlobalExceptionHandler (RFC 9457 ProblemDetail), ShareExpiredException
```

---

## 3. Core Flows

### Authentication & Session Lifecycle
1. Registration validates strong password rules (`8+` chars with upper, lower, digit, special character), uniqueness of email/username, and hashes with BCrypt.
2. Sign-in (`LoginController`) checks `LoginRateLimiterService` (`429`) and account lockout (`423`), authenticates credentials, and verifies active 2FA state.
3. If 2FA is enabled, login returns `202 Accepted` with `PENDING_2FA_EMAIL` stored in session (`300s` TTL, max `5` attempts) until `/api/auth/login/verify-2fa` validates a TOTP OTP or single-use BCrypt recovery code.
4. `SessionManagementService` records every authenticated HTTP session in `user_sessions`; `SessionTrackingFilter` rejects revoked sessions (`401`).

### Streaming Upload, Chunked Ingestion & Verified Download
- Standard and batch uploads (`/api/upload`, `/api/upload/batch`) stream through `FileValidationService` (extension, content-type, magic-byte inspection) and `MalwareScanService` (ClamAV `INSTREAM` when enabled) into `FileEncryptionService`.
- Large files stream chunks (`/api/upload/chunk/*`) to disk under `chunk-uploads/`, assemble sequentially into a temp file, encrypt without holding full ciphertext in JVM heap, and delete temporary chunk files.
- Downloads (`VerifiedFileDeliveryService.streamDownload`) decrypt to a temporary file first—forcing AES-256-GCM tag verification AND SHA-256 checksum comparison before releasing bytes over `StreamingResponseBody`.

### Real-Time Notifications & Scheduled Maintenance
- `NotificationService` persists inbox records (`notifications`) and pushes live alerts to active subscribers via SSE (`/api/notifications/stream`).
- `MaintenanceScheduler` prunes expired verification tokens, expires due shares cleanly (triggering notifications), removes abandoned chunk upload sessions, and enforces audit log retention.
