# SecureVault — Enterprise Encrypted File Storage & Sharing Platform

SecureVault is an enterprise-oriented Spring Boot + MySQL secure file transfer and storage platform featuring per-file AES-256-GCM envelope encryption, key rotation, TOTP two-factor authentication, expiring & download-capped sharing links with QR codes, chunked uploads, versioning, folders, real-time SSE notifications, security audit logging, and storage analytics.

---

## Key Features

- **Envelope Cryptography & Integrity:**
  - Every upload receives a fresh 256-bit DEK (`AES/GCM/NoPadding`, random 12-byte IV), wrapped with an active versioned Key Encryption Key (`kek-vN`) stored outside the web root (`keys/`).
  - Seamless backward compatibility with legacy `v1`/`v2` encrypted files.
  - Non-destructive KEK rotation (`POST /api/security/keys/rotate`) re-wraps DEKs without re-encrypting ciphertext payloads.
  - Pre-streaming integrity verification: AES-GCM authentication tag and SHA-256 checksum are verified before releasing download or preview bytes.
- **Authentication, 2FA & Session Governance:**
  - Strong password policy + BCrypt hashing, sliding-window login rate limiting (`429`), and temporary account lockout (`423`).
  - TOTP 2FA with headless ZXing SVG QR codes, AES-256-GCM encrypted secrets (`ENC:v1:`), and BCrypt single-use recovery codes.
  - Profile management, email verification tokens, password reset flow, active session tracking, and remote/all-device sign-out.
- **File Management & Preview:**
  - Drag-and-drop multi-file uploads, resumable chunked uploads for large files (`/api/upload/chunk/*`), SHA-256 duplicate checks, and optional ClamAV `INSTREAM` scanning hook.
  - Virtual folders, search/filter/sort/pagination, grid/list views, file versioning & restore, soft-delete Trash recovery, and bulk ZIP export.
  - Safe inline previews for PDFs, images, and text files with CSP & `nosniff` security headers.
- **Controlled Sharing & Trusted Friends Network:**
  - Bidirectional friend requests, user search, paginated friends list, and optional `friendsOnly` share enforcement (friendship never grants automatic file access).
  - Batch recipient sharing with `VIEW_ONLY` or `DOWNLOAD` permissions, expiry presets (`1H`, `24H`, `7D`, custom), download caps, instant revocation, and share history.
  - Tokenized public share links (hashed SHA-256 in DB) with optional passwords, expiry, download limits, QR codes, and a standalone `/share-link.html` portal.
- **Observability, Real-Time Alerts & Analytics:**
  - Real-time SSE notification inbox (`/api/notifications/stream`) + paginated Notification Center.
  - SQL-aggregated Storage Analytics dashboard (quota usage, category breakdown, 7-day upload/download trends, top downloaded files).
  - Immutable security audit log timeline with proxy header protection.

---

## Technology Stack

- **Backend:** Java 25, Spring Boot 4.1.2, Spring Security, Spring Data JPA / Hibernate 7.4, Jakarta Validation, ZXing 3.5.3
- **Database:** MySQL 8.x
- **Frontend:** Vanilla HTML5, CSS3 (dark charcoal/emerald SaaS UI), ES2022 JavaScript
- **DevOps:** Docker multi-stage image, `docker-compose.yml`, GitHub Actions CI

---

## Prerequisites & Quick Start

1. Ensure **Java 25** and **MySQL 8.x** are installed and create database `secure_file_transfer`.
2. Copy [`src/main/resources/application-local.yml.example`](file:///d:/SFT/secure-file-transfer/src/main/resources/application-local.yml.example) to `application-local.yml` and set your MySQL username and password.
3. Run the application:
   - Windows: `.\mvnw.cmd spring-boot:run`
   - Linux/macOS: `./mvnw spring-boot:run`
4. Open `http://localhost:8080`.

### Docker Deployment
1. Copy `.env.example` to `.env` and configure secrets.
2. Run: `docker compose up --build -d`

### Running Tests
- Windows: `.\mvnw.cmd clean compile` then `.\mvnw.cmd test`
- Linux/macOS: `./mvnw clean compile` then `./mvnw test`

---

## Detailed Documentation

- [`docs/PROJECT_AUDIT.md`](file:///d:/SFT/secure-file-transfer/docs/PROJECT_AUDIT.md) — Codebase audit & post-implementation resolution report
- [`docs/ARCHITECTURE.md`](file:///d:/SFT/secure-file-transfer/docs/ARCHITECTURE.md) — Layered design, auth flows, streaming pipeline
- [`docs/ENCRYPTION_DESIGN.md`](file:///d:/SFT/secure-file-transfer/docs/ENCRYPTION_DESIGN.md) — Envelope DEK/KEK encryption, backward compatibility, key rotation
- [`docs/SECURITY.md`](file:///d:/SFT/secure-file-transfer/docs/SECURITY.md) — Security controls, header policy, threat mitigation
- [`docs/DATABASE_SCHEMA.md`](file:///d:/SFT/secure-file-transfer/docs/DATABASE_SCHEMA.md) & [`src/main/resources/db/migration/V1__baseline_schema.sql`](file:///d:/SFT/secure-file-transfer/src/main/resources/db/migration/V1__baseline_schema.sql) — 13-table MySQL schema & indexes
- [`docs/API_DOCUMENTATION.md`](file:///d:/SFT/secure-file-transfer/docs/API_DOCUMENTATION.md) — Complete REST & SSE endpoint reference
- [`docs/DEPLOYMENT.md`](file:///d:/SFT/secure-file-transfer/docs/DEPLOYMENT.md) — Local, Docker, environment variable, and backup operations
- [`docs/TESTING.md`](file:///d:/SFT/secure-file-transfer/docs/TESTING.md) — Unit, MockMvc integration, and security test coverage
