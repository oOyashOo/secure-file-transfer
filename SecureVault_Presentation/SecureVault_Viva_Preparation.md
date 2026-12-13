# SecureVault – External Viva & Project Evaluation Preparation

**Project:** SecureVault – Secure File Transfer System  
**Student:** Yash Somani (Bachelor of Engineering – Information Technology, MBM University, Jodhpur)  
**Verified Stack:** Java 25, Spring Boot 4.1.2, Spring Security, Spring Data JPA, MySQL 8.x, HTML5/CSS3/JS, AES-256-GCM, SHA-256, BCrypt, TOTP 2FA, Google OAuth2, S3-Compatible Storage  

---

### Q1. Why did you choose SecureVault as your B.E. project?
**Answer:** Digital file exchange is part of almost every academic, personal, and enterprise workflow, yet common tools either store files without per-object encryption, rely on weak static links, or provide no way to verify whether a downloaded file was altered. I wanted to build a practical cybersecurity-focused web system where I implement every security layer myself—authentication, access control, AES-256-GCM envelope encryption, SHA-256 integrity verification, key rotation, and audit logging—rather than relying on opaque third-party SDKs.

---

### Q2. What exact security problems does SecureVault solve?
**Answer:** It addresses six core vulnerabilities of conventional file sharing:
1. **Plaintext storage exposure:** Every uploaded file is encrypted with a unique 256-bit Data Encryption Key (DEK) using AES-256-GCM before storage.
2. **File tampering or silent corruption:** A SHA-256 cryptographic digest is computed at upload and verified in constant time before any byte is released on download.
3. **Brute-force and credential attacks:** Passwords use salted BCrypt (`BCryptPasswordEncoder`), logins are rate-limited (`LoginRateLimiterService`), accounts lock for 15 minutes after 5 failed attempts (`AccountSecurityService`), and optional TOTP 2FA protects accounts.
4. **Uncontrolled link forwarding:** Public share links store only SHA-256 hashes of random tokens and support expiration timers, download caps, BCrypt passwords, `VIEW_ONLY` mode, and instant revocation.
5. **Broken access control (IDOR):** Method-level `@PreAuthorize` checks and owner-scoped database queries verify authorization on every request.
6. **Lack of accountability:** `SecurityActivityLog` records sign-ins, uploads, downloads, revocations, integrity failures, and key rotations with timestamps and client IPs.

---

### Q3. Why did you choose Java Spring Boot for the backend?
**Answer:** Spring Boot provides production-grade security primitives out of the box—specifically `Spring Security` filter chains, `@EnableMethodSecurity` (`@PreAuthorize`), `BCryptPasswordEncoder`, Spring Data JPA transaction management (`@Transactional`), Jakarta Bean Validation, and native OAuth2 client integration. Coupled with Java 25's built-in `javax.crypto` (AES-GCM), `MessageDigest` (SHA-256), and `java.net.http.HttpClient`, we achieved enterprise-grade cryptography and S3 object storage without adding bloated third-party crypto dependencies.

---

### Q4. Why did you choose MySQL as the database?
**Answer:** SecureVault requires strict relational integrity and ACID transactions across users, folders, file metadata, version history, friend requests, direct shares, public links, session revocation records, and audit logs. MySQL 8.x (with InnoDB foreign keys and indexes across 13 normalized tables defined in `V1__baseline_schema.sql`) ensures atomic updates—for instance, verifying and incrementing a share link's `download_count` inside a `@Transactional` boundary so download caps cannot be bypassed easily.

---

### Q5. How does AES-256-GCM work in SecureVault?
**Answer:** In `FileEncryptionService.java`, SecureVault implements **Envelope Encryption** using `Cipher.getInstance("AES/GCM/NoPadding")`:
- For every uploaded file, `KeyGenerator` generates a fresh random **256-bit Data Encryption Key (DEK)**.
- `SecureRandom` generates a unique **12-byte Initialization Vector (IV / nonce)**.
- AES-256-GCM encrypts the file stream using that DEK and IV, producing ciphertext plus a **128-bit authentication tag**.
- The encrypted artifact saved to storage has the layout: `[12-byte IV | ciphertext | 16-byte GCM authentication tag]`.
- Finally, the DEK itself is encrypted ("wrapped") using the active **Key Encryption Key (KEK)** (`kek-v3+`), and only the wrapped DEK and `keyVersion` are saved in MySQL (`file_metadata`).

---

### Q6. What is the difference between Encryption and Hashing?
**Answer:**
- **Encryption (AES-256-GCM)** is a **two-way (reversible)** transformation using a secret key. Anyone holding the key (and IV/tag) can decrypt ciphertext back to the original file. Its primary goal is **confidentiality** (plus ciphertext integrity via GCM's tag).
- **Hashing (SHA-256)** is a **one-way (irreversible)** mathematical function with no secret key. You cannot reconstruct the original file from its 64-character hex digest. Its goal is **data integrity verification** and duplicate/token matching.
- **Password Hashing (BCrypt)** is a specialized slow, salted one-way hash specifically engineered to resist brute-force and GPU cracking attacks.

---

### Q7. Why did you choose SHA-256 for file integrity verification?
**Answer:** SHA-256 belongs to the SHA-2 cryptographic hash family, produces a 256-bit (64-hex-character) digest, and exhibits strong collision resistance and the avalanche effect—changing even a single bit in a 100 MB file completely alters the output hash. It is natively built into Java's `MessageDigest.getInstance("SHA-256")` and enables both pre-release file verification and duplicate detection without storing plaintext copies.

---

### Q8. Why did you use BCrypt instead of SHA-256 for user passwords?
**Answer:** SHA-256 is designed to be extremely fast, which makes it unsuitable for passwords because attackers with GPUs can test billions of hashes per second, and identical passwords produce identical hashes without per-user salts. `BCryptPasswordEncoder` automatically generates a unique cryptographic salt per password and includes an adaptive work factor (cost parameter) that deliberately slows down hashing, making brute-force and rainbow-table attacks impractical.

---

### Q9. What is the role of the Authentication Tag in AES-GCM?
**Answer:** AES-GCM is an **AEAD (Authenticated Encryption with Associated Data)** cipher. In addition to encrypting bytes (CTR mode), Galois Counter Mode computes a **128-bit authentication tag** over the ciphertext. During decryption in `FileEncryptionService`, Java verifies that tag automatically before finalizing decryption. If anyone flips even one bit in the `.enc` file on disk or cloud storage, decryption immediately throws `AEADBadTagException` and fails safely.

---

### Q10. How are encryption keys generated, stored, and rotated?
**Answer:** Keys are managed in two tiers by `KeyStorageProvider` (`FileSystemKeyStorageProvider`) and `KeyManagementService`:
1. **Per-file DEK:** Generated freshly per upload via 256-bit AES `KeyGenerator`, then wrapped under the active KEK and stored in `file_metadata.wrapped_data_key`.
2. **KEK Storage:** Versioned KEKs (`kek-v3`, `kek-v4`, ...) and `totp-kek` are stored separately in the `keys/` directory (never in the database alongside `file_metadata`). In stateless cloud deployments (such as Render), `APP_ENCRYPTION_MASTER_KEY` deterministically derives the exact `kek-vN` key via `HMAC-SHA256("SecureVault:file-kek:" + keyVersion)` so files remain decryptable after container restarts.
3. **Key Rotation (`/api/security/keys/rotate`):** Creates `kek-v(N+1)` and **re-wraps only the small DEKs** from the old KEK to the new KEK without re-encrypting file payloads on disk or S3.

---

### Q11. Walk me through what happens internally during a File Upload.
**Answer:**
1. Client sends `POST /api/upload` (or chunked `/api/upload/chunk/init` -> `/{uploadId}` -> `/complete`) with an authenticated `JSESSIONID`.
2. `SessionTrackingFilter` verifies the session is active and not revoked.
3. `FileValidationService.validateUpload()` checks non-empty size (<= 500 MB), sanitizes the filename against path traversal, rejects dangerous extensions (e.g., `.exe`, `.bat`, `.sh`), and inspects leading **magic bytes** to prevent spoofed file types.
4. `MalwareScanService.scanInputStream()` streams bytes to ClamAV (`zINSTREAM` on TCP `3310`) if enabled, or returns `NOT_CONFIGURED` when disabled.
5. `FileService.uploadFile()` computes the plaintext **SHA-256 hash** (`Hash A`) and passes the stream to `FileEncryptionService`, which generates a unique 256-bit DEK + 12-byte IV, encrypts via AES-256-GCM, wraps the DEK with the active KEK, and stores the `.enc` payload via `EncryptedObjectStorage` (local disk or S3/Backblaze B2).
6. Metadata (`sha256_hash`, `wrapped_data_key`, `key_version`, `encryption_scheme`, `owner_id`) is persisted in MySQL and logged in `security_activity_logs`.

---

### Q12. Walk me through what happens internally during a File Download.
**Answer:**
1. User requests `POST /api/files/{fileId}/download`, `POST /api/files/shares/{shareId}/download`, or public `GET /api/share-links/public/{token}/download?ticket=...`.
2. Backend checks ownership (`getOwnedFile`) or active share permissions (not revoked, not expired, `VIEW_ONLY` blocked from download, under `maxDownloads`).
3. `VerifiedFileDeliveryService.streamDownload()` fetches the `.enc` stream from `EncryptedObjectStorage`, unwraps the file's DEK using `key_version`, and decrypts via AES-256-GCM (verifying the 128-bit GCM auth tag).
4. It recomputes the **SHA-256 hash** (`Hash B`) of the decrypted temporary file and compares it against stored `Hash A` using constant-time `MessageDigest.isEqual`.
5. If matched, it logs `FILE_DOWNLOAD`, increments `downloadCount`, deletes the temporary file in a `finally` block after streaming, and responds with `Content-Length`, `Cache-Control: no-store`, and `X-Content-Type-Options: nosniff`.

---

### Q13. How does SecureVault detect and handle file tampering?
**Answer:** SecureVault provides **two independent tamper checks**:
1. **Ciphertext tampering:** AES-256-GCM validates its 128-bit authentication tag during decryption and throws `AEADBadTagException` if encrypted bytes were modified.
2. **Post-decryption integrity verification:** `VerifiedFileDeliveryService.verifySha256()` compares the decrypted file's SHA-256 hash against the original upload's `sha256_hash` in constant time (`MessageDigest.isEqual` prevents timing side-channels). On mismatch, the server deletes the temp file, returns **HTTP 422**, logs `INTEGRITY_FAILURE` to `SecurityActivityLog`, and releases zero bytes to the client.

---

### Q14. How does access revocation work across sessions, shares, and public links?
**Answer:** Every revocation is enforced strictly on the server:
- **Direct Share Revocation (`DELETE /api/shares/{id}`):** Marks `FileShare.revoked = true` in MySQL and logs `SHARE_REVOKED`. Any subsequent download or preview query uses `revokedFalse` filters and fails immediately.
- **Public Share Link Revocation (`DELETE /api/share-links/{id}`):** Marks `ShareLink.revoked = true`, immediately blocking `getPublicLinkInfo`, `authorize`, `download`, and `preview`.
- **Session Revocation (`DELETE /api/auth/sessions/{id}` or password change):** Sets `UserSession.revoked = true`. On the very next request, `SessionTrackingFilter` (`OncePerRequestFilter` before `AuthorizationFilter`) clears the `SecurityContext`, invalidates the `HttpSession`, and returns `401 Unauthorized`.

---

### Q15. How does session-based authentication work, and why is it secure here?
**Answer:** After successful login (and optional TOTP verification), `LoginController` stores the authenticated `UserPrincipal` in Spring Security's `HttpSessionSecurityContextRepository`, issuing a `JSESSIONID` cookie configured with `httpOnly=true`, `sameSite=lax`, and `secure=true` in production (`application-prod.properties`). In addition, `SecurityConfig` sets `maximumSessions(1)`, and `SessionTrackingFilter` ties every `HttpSession` ID to the `user_sessions` table in MySQL so users can audit active devices (IP + User-Agent) and revoke sessions remotely.

---

### Q16. How is Google OAuth2 implemented in SecureVault?
**Answer:** Using Spring Security's `oauth2Login` wired in `SecurityConfig` (activated automatically when `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` are provided):
1. Clicking "Continue with Google" hits `/oauth2/authorization/google` and redirects to Google OpenID Connect.
2. Upon callback, `OAuth2LoginSuccessHandler` extracts `sub`, `email`, `email_verified`, and `name`.
3. `GoogleOAuthService` rejects unverified emails (`email_verified != true`), prevents hijacking mismatched `google_sub` links, and either links an existing account (`LOCAL,GOOGLE`) or provisions a new `GOOGLE` account with a secure random BCrypt password.
4. Crucially, `OAuth2LoginSuccessHandler` still enforces SecureVault's account lockout policy and redirects to `/login.html?oauth2fa=1` if the user has TOTP 2FA enabled—preventing OAuth from bypassing 2FA.

---

### Q17. How does Two-Factor Authentication (2FA) work internally?
**Answer:** Implemented in `TotpService` and `TwoFactorController` following **RFC 6238 (TOTP)**:
1. During setup, `TotpService` generates a 20-byte `SecureRandom` Base32 secret (`pendingTwoFactorSecret`), encrypts it at rest with AES-256-GCM (`SecretEncryptionService` using `totp-kek`), and uses `QrCodeService` (ZXing) to return an SVG QR code encoding the `otpauth://totp/...` URI (`HMAC-SHA1`, 6 digits, 30-second window).
2. Enabling 2FA requires verifying a live 6-digit OTP (`±1` step clock-skew tolerance, constant-time `MessageDigest.isEqual` check), then moves the encrypted secret to `twoFactorSecret` and generates **8 single-use 8-character recovery codes** stored as BCrypt hashes in `two_factor_recovery_codes`.
3. During login, after password or Google verification, `SecurityContext` stays cleared while `PENDING_2FA_EMAIL` is held in session for 300 seconds (max 5 attempts) until `/api/auth/login/verify-2fa` succeeds.

---

### Q18. How does File Sharing work, and why doesn't friendship automatically grant file access?
**Answer:** SecureVault enforces the **Principle of Least Privilege**:
- `FriendService` manages social trust (`PENDING`, `ACCEPTED`, `REJECTED` in `friend_requests`) so users can build a collaborator list safely.
- However, being accepted friends does **not** expose any vault files. To share a file, the owner must explicitly invoke `FileShareService.shareFile()` (or batch share), creating a `file_shares` record bound to one file, one recipient, an explicit permission (`DOWNLOAD` or `VIEW_ONLY`), an optional expiration (`1H`, `24H`, `7D`, or custom), and an optional `maxDownloads` cap.
- Even if two users are friends, `@PreAuthorize` and `findWithFileByIdAndRecipientAndRevokedFalse` reject access unless an active, unexpired grant exists for that exact file and recipient.

---

### Q19. How do Public QR Share Links avoid exposing sensitive tokens or breaking on mobile?
**Answer:** In `ShareLinkService` and `ShareLinkController`:
1. The system generates a 24-byte (192-bit) `SecureRandom` token, embeds it in `/share-link.html?token=...` (using configurable `PUBLIC_BASE_URL`), renders a crisp ZXing SVG QR code, and saves **only the SHA-256 hash** (`token_hash`) in MySQL. Even a database breach cannot forge active share URLs.
2. Public downloads use an **Authorize-then-Stream** pattern: `POST /api/share-links/public/{token}/authorize` checks link validity, optional BCrypt password, expiry, and `verifyArtifactAvailable()` before issuing a 120-second single-use download ticket. `GET /api/share-links/public/{token}/download?ticket=...` then triggers a native browser file download with exact `Content-Length`, ensuring mobile browsers save the file cleanly without wasting download quota on missing files or failed requests.

---

### Q20. Why does the Security Center show `Malware Scanner: NOT_CONFIGURED` on Render while active locally?
**Answer:** `MalwareScanService` connects over TCP (`zINSTREAM`, port `3310`) to a ClamAV daemon (`clamd`). Locally, `docker-compose.yml` can run the `securevault-clamav` container alongside the app. However, free cloud containers like Render Free Tier provide 512 MB RAM and single-container deployment, whereas `clamd` requires ~1–1.5 GB+ RAM to load virus signature databases. Because `MalwareScanService` is **fail-closed** (rejecting all uploads if enabled while unreachable), `application-prod.properties` sets `APP_MALWARE_SCAN_ENABLED=false` by default and reports `NOT_CONFIGURED` honestly rather than falsely claiming files are malware-scanned. Meanwhile, `FileValidationService` magic-byte checks remain active on every upload.

---

### Q21. What happens if someone renames `virus.exe` to `notes.pdf` and uploads it?
**Answer:** It is immediately blocked with HTTP 400. `FileValidationService` explicitly distrusts `file.getContentType()` and filename extensions alone. Instead, it reads the file's leading binary **magic bytes** (`0x25 0x50 0x44 0x46` = `%PDF` for PDFs, `0x89 0x50 0x4E 0x47` for PNG, etc.) and also rejects executable headers such as Windows PE (`4D 5A` = `MZ`). This behavior is directly verified by 12 unit tests in `FileValidationServiceTest`.

---

### Q22. How did you handle cloud container restarts where local disk files are ephemeral?
**Answer:** Cloud PaaS containers like Render wipe local container filesystems on redeploy. We solved both halves of persistence without external SDK bloat:
1. **Encrypted Object Persistence:** Built `EncryptedObjectStorage` with `S3CompatibleObjectStorage` using pure Java `HttpClient` and **AWS Signature V4 (`UNSIGNED-PAYLOAD`)** to stream `.enc` files directly to S3-compatible buckets (configured with **Backblaze B2** in production, and compatible with Cloudflare R2 / AWS S3).
2. **Deterministic KEK Recovery:** When `APP_ENCRYPTION_MASTER_KEY` is configured, `FileSystemKeyStorageProvider` derives `kek-vN` deterministically via `HMAC-SHA256`, allowing existing cloud-stored `.enc` files to decrypt seamlessly even after fresh container redeploys.

---

### Q23. How does SecureVault support large file uploads without timing out?
**Answer:** `ChunkUploadController` (`/api/upload/chunk/*`) and `ChunkUploadService` support resumable multi-part chunked uploads up to **500 MB** (`spring.servlet.multipart.max-file-size=500MB`). A client initializes a session (`/init` creating a row in `chunk_upload_sessions`), uploads numbered chunks (`/{uploadId}`), and calls `/complete` to assemble, magic-byte validate, SHA-256 hash, and AES-256-GCM encrypt the final file. An hourly `@Scheduled` job in `MaintenanceScheduler` purges abandoned expired chunk sessions (`24h` TTL).

---

### Q24. Are there any non-obvious security nuances or current limitations in your project?
**Answer:** Yes, and documenting them honestly is good security engineering:
1. **CSRF Protection:** `SecurityConfig` disables Spring Security's default CSRF token for `/api/**` because this is a same-origin browser application using `SameSite=Lax` session cookies. Opening the API to cross-origin third-party clients would require enabling CSRF tokens or token-based auth.
2. **Email Delivery:** Password-reset and verification tokens are generated securely (`SecureRandom`, SHA-256 hashed in `verification_tokens`), while an outbound SMTP mailer is not yet wired for public email dispatch.
3. **Server-Mediated Encryption vs. Zero-Knowledge E2EE:** Encryption/decryption happens on the Spring Boot backend so the server can enforce `VIEW_ONLY` inline previews, SHA-256 checks, share expiration, and key rotation; migrating encryption to browser WebCrypto would be a natural enterprise evolution.

---

### Q25. How did you test and validate SecureVault?
**Answer:** I built a comprehensive automated suite of **51 JUnit 5 and MockMvc tests across 17 test classes**, verified locally with `mvnw test -B` against MySQL 8 (**51 run, 0 failures, 0 errors, 0 skipped**) and automated on every push via GitHub Actions CI (`.github/workflows/ci.yml`). Coverage includes:
- `EnvelopeEncryptionTest` & `FileEncryptionFlowTest` (DEK uniqueness, KEK rotation, `AEADBadTagException` tampering)
- `SecurityAndIntegrationWebTest` (MockMvc registration, lockout, upload/download, sharing, TOTP 2FA)
- `PublicShareAndE2EFlowTest` (QR link authorize/download, missing-artifact guard, versioning, trash, analytics)
- `FileValidationServiceTest` (12 tests for magic bytes & EXE rejection)
- `GoogleOAuthSignInTest` & `GoogleOAuthEnabledTest` (6 OIDC & 401 enforcement tests)
- `FileShareExpiryTest`, `ShareLinkAndPermissionsTest`, `MalwareScanServiceTest`, `S3CompatibleObjectStorageTest`, `TotpServiceTest`, `AuthSecurityHelpersTest`, `FileSystemKeyStorageProviderTest`, `FileManagementPhase5Test`, `StorageAnalyticsServiceTest`.

---

### Q26. What improvements would you build in Version 2.0 of SecureVault?
**Answer:**
1. **Cloud KMS / HSM Key Storage:** Replace filesystem/env master-key derivation with AWS KMS or HashiCorp Vault envelope wrapping.
2. **Dedicated Malware Scanning Microservice:** Deploy `clamd` on an isolated 2 GB+ RAM node so production uploads gain live virus scanning alongside magic-byte checks.
3. **Optional Client-Side WebCrypto E2EE:** Add optional browser-side encryption before upload for zero-trust enterprise rooms.
4. **Transactional SMTP Mailer:** Dispatch verification, password reset, and expiry alerts over external email.
5. **Audit Export & RBAC:** Support signed CSV/JSON audit log exports and organization/team role-based policies.
