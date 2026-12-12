# SecureVault — Testing & Quality Assurance

---

## 1. Test Suite Overview

### Unit & Component Tests (`src/test/java/...`)
- `AuthSecurityHelpersTest`: Strong password policy validation, login sliding rate limiter window & reset, temporary account lockout checks, AES-256-GCM TOTP secret encryption/decryption (`ENC:v1:`).
- `TotpServiceTest`: RFC 6238 secret generation, otpauth URI formatting, valid/invalid OTP checks.
- `EnvelopeEncryptionTest`: Envelope AES-256-GCM roundtrip, KEK rotation (`kek-v1` -> `kek-v2`) & DEK re-wrapping without file re-encryption, legacy `v1`/`v2` backward decryption.
- `FileEncryptionFlowTest`: PDF encryption to UUID `.enc` storage artifact and streaming decryption integrity.
- `FileSystemKeyStorageProviderTest`: Persistent key loading and version provisioning.
- `FileValidationServiceTest`: Magic-byte verification, text/binary inspection, traversal/disallowed filename rejection.
- `FileManagementPhase5Test`: Folder creation/uniqueness, file move/search, version archival & restoration, trash soft-delete/restore, active share deletion guard.
- `FileShareExpiryTest`: Direct share expiry presets (`1H`, `24H`, `7D`, `CUSTOM`), revocation, past expiry rejection.
- `ShareLinkAndPermissionsTest`: QR public share link password protection, `VIEW_ONLY` vs `DOWNLOAD`, `maxDownloads` cap exhaustion, expired/revoked rejection.
- `MalwareScanServiceTest`: Explicit `NOT_CONFIGURED` reporting vs Clamd `OK`/`FOUND` protocol handling and fail-closed outage handling.
- `StorageAnalyticsServiceTest`: Quota calculations, category distributions, download counters.
- `SecureFileTransferApplicationTests`: Full Spring Boot application context & JPA bootstrap check.

### Full-Stack Security & Integration MockMvc Tests (`SecurityAndIntegrationWebTest`)
Runs end-to-end against `SpringBootTest` + `SecurityMockMvcConfigurers.springSecurity()` + live MySQL with UUID-scoped synthetic test users (automatically cleaned up in `@AfterEach`):
- Registration validation (weak password rejection, duplicate email rejection).
- Authenticated upload, `StreamingResponseBody` (`asyncDispatch`) decryption & SHA-256 verification, inline text preview, and ciphertext bit-flip GCM tag rejection.
- Path traversal upload rejection (`../../etc/passwd.txt`) and cross-user IDOR rejection (`4xx` on other user's download, preview, delete, timeline, versions, share).
- TOTP 2FA setup/QR SVG, login `202 Accepted` challenge, unverified pending-session blocking, recovery-code sign-in, session list & revocation (`SessionTrackingFilter` rejects revoked session with `401`).
- Friend request lifecycle, friends-only sharing enforcement, `VIEW_ONLY` share preview allowed / download forbidden (`403`), share revocation, and password-protected QR share link `maxDownloads = 1` enforcement.
- Brute-force login rate limiter (`429`) & lockout (`423`).

---

## 2. Running Tests

Windows:
```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd test
```

Linux / macOS:
```bash
./mvnw clean compile
./mvnw test
```

> Note: `@SpringBootTest` tests (`SecureFileTransferApplicationTests` and `SecurityAndIntegrationWebTest`) connect to the configured MySQL database (e.g., `localhost:3306/secure_file_transfer` via `application-local.yml` or `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`).
