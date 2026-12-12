# SecureVault — Security Controls & Threat Model

---

## 1. Implemented Security Controls

| Domain | Control Implemented | Enforcement Point |
|---|---|---|
| **Authentication** | BCrypt password hashing; strong password policy (min 8 chars, upper, lower, digit, symbol) | `UserService`, `SecurityConfig` |
| **Brute-Force Defense** | Per-(IP, email) sliding rate limit (`429 Too Many Requests`) + account lockout (`423 Locked`) | `LoginController`, `LoginRateLimiterService`, `AccountSecurityService` |
| **Two-Factor Auth (2FA)** | TOTP RFC 6238 (`±1` step window), ZXing SVG QR codes, AES-256-GCM encrypted TOTP secrets (`ENC:v1:`), BCrypt-hashed single-use recovery codes | `TotpService`, `SecretEncryptionService`, `TwoFactorController`, `LoginController` |
| **Session Governance** | `HttpSession` tracking table (`user_sessions`), immediate session revocation, "Logout All Devices", automatic other-session invalidation on password change | `SessionManagementService`, `SessionTrackingFilter`, `AccountController` |
| **Authorization & IDOR Prevention** | `@PreAuthorize` service guards (`authentication.name == ...`); owner-scoped lookups (`findByIdAndOwner`); separate share-scoped endpoints (`/api/files/shares/{shareId}/*`); expired/revoked/cap-exhausted rejection | `FileService`, `FileShareService`, `ShareLinkService`, `FolderService`, `FriendService` |
| **Upload & Path Security** | Extension/MIME/magic-byte check (`FileValidationService`), path traversal sanitization, UUID-prefixed server storage filenames, optional ClamAV TCP `INSTREAM` scan (`fail-closed` configurable) | `UploadController`, `ChunkUploadController`, `MalwareScanService` |
| **Delivery & XSS Headers** | `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, strict CSP (`default-src 'self'`), safe `Content-Disposition` | `SecurityConfig`, `VerifiedFileDeliveryService` |
| **Secret Hygiene** | Credentials externalized to env vars / gitignored `application-local.yml`; keys, ciphertext, chunks, and temp files ignored in `.gitignore`; dev verification tokens disabled by default (`app.auth.expose-dev-tokens=false`) | `application.properties`, `.gitignore` |
| **Audit Logging** | Immutable event logging (`LOGIN_*`, `TWO_FA_*`, `FILE_*`, `UNAUTHORIZED_ACCESS`, `KEY_ROTATION`) with untrusted `X-Forwarded-For` disabled by default (`app.security.trust-proxy-headers=false`) | `SecurityLogService`, `SecurityActivityLog` |

---

## 2. Data Never Logged or Exposed

- Plaintext passwords, `twoFactorSecret`, `pendingTwoFactorSecret`, recovery codes, wrapped or raw DEKs/KEKs, public share tokens (only SHA-256 `tokenHash` stored), and verification/reset tokens (only SHA-256 `tokenHash` stored).
- Internal filesystem directories (`keys/`, `encrypted-uploads/`, `decrypted-uploads/`, `chunk-uploads/`) are never returned in any API response.
