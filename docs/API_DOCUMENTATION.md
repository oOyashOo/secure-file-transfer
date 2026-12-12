# SecureVault — REST API Documentation

All authenticated endpoints require an active `JSESSIONID` session established via `/api/auth/login` (plus `/api/auth/login/verify-2fa` when 2FA is enabled).

---

## 1. Authentication, Account & Sessions (`/api/auth`)

| Method | Path | Params / Body | Description |
|---|---|---|---|
| `POST` | `/api/auth/register` | JSON `{username, email, password}` or Form | Register user (`8+` chars, strong policy, BCrypt hashed). |
| `POST` | `/api/auth/login` | `email`, `password` | Authenticates user; returns `202` `{twoFactorRequired: true}` if 2FA active. Rate-limited (`429`) & lockable (`423`). |
| `POST` | `/api/auth/login/verify-2fa` | `otp` | Completes login via TOTP OTP or single-use recovery code. |
| `POST` | `/api/auth/logout` | — | Revokes session tracking record and invalidates `HttpSession`. |
| `GET` | `/api/auth/me` | — | Returns `{email, username, twoFactorEnabled}`. |
| `GET` | `/api/auth/profile` | — | Returns `UserProfileResponse` (`id`, `username`, `displayName`, `email`, `emailVerified`, `twoFactorEnabled`, `remainingRecoveryCodes`). |
| `PUT` | `/api/auth/profile` | `username?`, `displayName?` | Updates username/display name. |
| `POST` | `/api/auth/change-password` | `currentPassword`, `newPassword` | Changes password and invalidates other sessions. |
| `POST` | `/api/auth/resend-verification` | — | Issues SHA-256-hashed email verification token. |
| `POST` | `/api/auth/verify-email` | `token` | Marks user email verified (public). |
| `POST` | `/api/auth/password-reset/request` | `email` | Issues expiring reset token (public). |
| `POST` | `/api/auth/password-reset/confirm` | `token`, `newPassword` | Resets password cleanly (public). |
| `GET` | `/api/auth/sessions` | — | Lists active sessions for current user. |
| `DELETE` | `/api/auth/sessions/{id}` | — | Revokes a tracked session immediately. |
| `POST` | `/api/auth/logout-all` | — | Revokes all active sessions for current user. |

### Two-Factor Authentication (`/api/auth/2fa`)
- `GET /status` — Returns `{enabled, remainingRecoveryCodes}`.
- `POST /setup` — Generates encrypted pending TOTP secret + `{secret, otpAuthUri, qrSvg}`.
- `POST /enable?otp=...` — Activates 2FA and returns one-time `{recoveryCodes}`.
- `POST /recovery-codes/regenerate?password=...&otp=...` — Replaces recovery codes.
- `POST /disable?password=...&otp=...` — Disables 2FA.

---

## 2. Files, Folders, Chunked Uploads & Versions

| Method | Path | Params / Body | Description |
|---|---|---|---|
| `POST` | `/api/upload` | `file` (multipart), `folderId?` | Validates, scans, and envelope-encrypts a file (`ENVELOPE_AES256_GCM`). |
| `POST` | `/api/upload/batch` | `files` (multipart[]), `folderId?` | Multi-file encrypted upload returning `FileMetadataResponse[]`. |
| `POST` | `/api/upload/chunk/init` | `filename`, `contentType?`, `totalSize`, `totalChunks`, `folderId?` | Starts chunked upload session (`uploadId`). |
| `POST` | `/api/upload/chunk/{uploadId}` | `chunkIndex`, `file` (chunk part) | Stores uploaded chunk part. |
| `GET` | `/api/upload/chunk/{uploadId}/status` | — | Returns uploaded chunk count & indices. |
| `POST` | `/api/upload/chunk/{uploadId}/complete` | — | Assembles chunks sequentially and encrypts file. |
| `GET` | `/api/files` | `q?`, `type?`, `folderId?`, `fromDate?`, `toDate?`, `trash?`, `sortBy?`, `sortDir?`, `page`, `size` | Paginated search/filter/sort over owner's vault (`folderId=-1` for Root). |
| `GET` | `/api/files/my-files` | — | Lists active non-deleted files for current user. |
| `GET` | `/api/files/duplicates?sha256=...` | `sha256` | Finds existing matching non-deleted files. |
| `PATCH` | `/api/files/{fileId}/move?folderId=...` | `folderId?` | Moves file to folder or Root (`null`). |
| `POST` | `/api/files/{fileId}/versions` | `file` (multipart) | Archives current version into `file_versions` and encrypts new version. |
| `GET` | `/api/files/{fileId}/versions` | — | Lists archived versions (`FileVersionResponse[]`). |
| `POST` | `/api/files/{fileId}/versions/{versionId}/restore` | — | Restores archived snapshot cleanly. |
| `GET` | `/api/files/{fileId}/timeline` | — | File-scoped security activity timeline (`SecurityLogResponse[]`). |
| `POST` | `/api/files/{fileId}/download` | — | Decrypts, verifies GCM + SHA-256, increments download count, streams file. |
| `GET` | `/api/files/{fileId}/preview` | — | Inline verified preview (`PDF`, images, safe text types). |
| `DELETE` | `/api/files/{fileId}?permanent=false` | `permanent` | Moves to Trash (`false`) or permanently purges (`true`, blocked if active shares exist). |
| `POST` | `/api/files/{fileId}/restore` | — | Restores file from Trash. |
| `POST` | `/api/files/bulk-delete?permanent=...` | JSON `[fileIds]` | Bulk trash/purge. |
| `POST` | `/api/files/bulk-download` | JSON `[fileIds]` | Decrypted, verified ZIP bundle download. |
| `GET/POST/PATCH/DELETE` | `/api/folders` (`/{id}`) | `name`, `parentId?` | Folder hierarchy CRUD. |

---

## 3. Sharing, QR Links, Friends, Notifications & Security

- **Direct Shares (`/api/shares`)**:
  - `POST /api/shares/{fileId}?recipientEmail=&expiryPreset=&expiresAt=&permission=&maxDownloads=&friendsOnly=`
  - `POST /api/shares/{fileId}/batch` (JSON `[emails]`)
  - `GET /api/shares/received`, `GET /api/shares/sent`, `GET /api/shares/history`, `DELETE /api/shares/{shareId}`
  - Recipient access: `POST /api/files/shares/{shareId}/download`, `GET /api/files/shares/{shareId}/preview`
- **Public QR Share Links (`/api/share-links`)**:
  - `POST /api/share-links/{fileId}?expiryPreset=&expiresAt=&permission=&maxDownloads=&password=` -> `ShareLinkResponse` (`shareUrl`, `qrSvg`)
  - `GET /api/share-links`, `DELETE /api/share-links/{id}`
  - Public access (no login required): `GET /api/share-links/public/{token}`, `POST /api/share-links/public/{token}/download?password=`
- **Friends (`/api/friends`)**: `/requests`, `/requests/received`, `/requests/sent`, `/requests/{id}/accept`, `/requests/{id}/reject`, `DELETE /requests/{id}`, `GET /api/friends`, `GET /api/friends/paged`, `GET /api/friends/search?query=`, `DELETE /api/friends/{friendId}`.
- **Notifications (`/api/notifications`)**: `GET /api/notifications`, `GET /api/notifications/paged`, `GET /api/notifications/unread-count`, `PATCH /{id}/read`, `PATCH /read-all`, `GET /stream` (`text/event-stream`).
- **Analytics & Security (`/api/analytics`, `/api/security`)**:
  - `GET /api/analytics/storage` -> quota, counts, breakdown, 7-day trends, top downloaded files, recent activity.
  - `GET /api/security/logs`, `GET /api/security/logs/paged?action=&page=&size=`
  - `GET /api/security/keys/status`, `POST /api/security/keys/rotate`
  - `GET /api/security/scanner-status`
