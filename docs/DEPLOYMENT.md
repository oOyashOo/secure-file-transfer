# SecureVault — Deployment & Operations Guide

---

## 1. Local Development Run

### Prerequisites
- Java 25 JDK
- MySQL 8.x running cleanly on `localhost:3306` with schema `secure_file_transfer`

### Configuration
1. Copy [`src/main/resources/application-local.yml.example`](file:///d:/SFT/secure-file-transfer/src/main/resources/application-local.yml.example) to `application-local.yml` (gitignored) in the repository root.
2. Fill in your local `spring.datasource.username` and `spring.datasource.password`.
3. Start the application:

On Windows:
```powershell
.\mvnw.cmd spring-boot:run
```

On Linux / macOS:
```bash
./mvnw spring-boot:run
```

Access: `http://localhost:8080`

---

## 2. Docker Compose Production-Style Deployment

1. Copy `.env.example` to `.env` and replace all `CHANGE_ME_*` placeholders with strong random credentials:
   ```bash
   cp .env.example .env
   ```
2. Build and start MySQL + SecureVault containers:
   ```bash
   docker compose up --build -d
   ```
   *(Optional)* To include a local ClamAV (`clamd`) container, set `APP_MALWARE_SCAN_ENABLED=true` and `CLAMAV_HOST=clamav` in `.env`, then run:
   ```bash
   docker compose --profile clamav up --build -d
   ```
3. Persistent storage volumes provisioned in `docker-compose.yml`:
   - `mysql_data` -> `/var/lib/mysql`
   - `vault_keys` -> `/app/keys` (DEK/KEK key wrapping store outside web root)
   - `vault_encrypted` -> `/app/encrypted-uploads`
   - `vault_decrypted` -> `/app/decrypted-uploads`
   - `vault_chunks` -> `/app/chunk-uploads`

---

## 3. Environment Variables Reference (`application.properties` / `application-prod.properties`)

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/secure_file_transfer...` | JDBC connection URI |
| `DB_USERNAME` | `root` | MySQL username |
| `DB_PASSWORD` | `""` | MySQL password |
| `SPRING_PROFILES_ACTIVE` | `default` | Set `prod` to enforce `SECURE` session cookies and hide stack traces |
| `APP_AUTH_EXPOSE_DEV_TOKENS` | `false` | Never enable `true` in production (returns reset/verify tokens in API body for local testing) |
| `APP_AUTH_REQUIRE_EMAIL_VERIFICATION` | `false` | Set `true` to block login until email verification token is redeemed |
| `APP_SECURITY_TRUST_PROXY_HEADERS` | `false` | Only set `true` behind a verified reverse proxy (TLS terminator) |
| `COOKIE_SECURE` | `true` (prod profile) | Enforce `Secure` flag on `JSESSIONID` session cookies |
| `APP_STORAGE_QUOTA_BYTES` | `1073741824` (1 GB) | Per-user storage quota |
| `APP_MALWARE_SCAN_ENABLED` | `false` | Enable ClamAV daemon TCP `INSTREAM` scanning (fails closed when unreachable) |
| `CLAMAV_HOST` | `localhost` | Hostname of `clamd` service (`clamav` in Docker Compose `--profile clamav`) |
| `CLAMAV_PORT` | `3310` | TCP port exposed by `clamd` |

---

## 4. Backup & Key Recovery

Back up **both** the MySQL database and the `keys/` directory (`vault_keys` volume) together. Encrypted payloads in `encrypted-uploads/` require their wrapped DEKs in `file_metadata.wrapped_data_key` (or `v1`/`v2` legacy keys) AND the corresponding KEK files under `keys/`. Never expose or commit `keys/` to source control.
