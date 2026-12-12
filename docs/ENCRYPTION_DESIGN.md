# SecureVault — Encryption & Key Management Design

---

## 1. Envelope Encryption Architecture (`ENVELOPE_AES256_GCM`)

Starting in Phase 4, every newly uploaded file uses two-tier envelope encryption in `FileEncryptionService`:

1. **Per-File Data Encryption Key (DEK):** A fresh 256-bit random AES key is generated via `SecureRandom` for every file upload, chunked assembly, and new file version.
2. **Payload Encryption:** Plaintext bytes are encrypted using `AES/GCM/NoPadding` with a unique 12-byte random IV (`iv || ciphertext || 128-bit GCM auth tag`) streamed in 64 KB blocks—avoiding full-file heap buffering.
3. **Key Wrapping (KEK):** The 256-bit DEK is encrypted with the active Key Encryption Key (`kek-vN`, stored server-side outside the web root in `keys/`) using `AES/GCM/NoPadding` and its own random 12-byte IV (`IV || wrappedDEK`), Base64-encoded into `file_metadata.wrapped_data_key`.
4. **Integrity Metadata:** Plaintext SHA-256 is computed during encryption and persisted in `file_metadata.sha256_hash`.

```text
Plaintext Stream ─▶ SHA-256 Digest ──────────────────────────────▶ file_metadata.sha256_hash
                 └─▶ Random 256-bit DEK + 12B IV ─▶ AES-GCM ─────▶ encrypted-uploads/<uuid>_<safe>.enc
                           │
                     KEK (kek-v1..N) + 12B IV ─▶ AES-GCM Wrap ───▶ file_metadata.wrapped_data_key
```

---

## 2. Backward Compatibility (`LEGACY_AES256_GCM` / `v1` & `v2`)

Previously uploaded files encrypted with shared key versions (`v1`, `v2`, where `wrapped_data_key` is `NULL`) remain readable without manual migration:
- When `wrappedDataKey` is present, `FileEncryptionService` unwraps the DEK using the KEK referenced by `file_metadata.key_version`.
- When `wrappedDataKey` is blank, `FileEncryptionService` falls back directly to the legacy key registered under `keyVersion` (`v1`/`v2`).
- Existing `AES-GCM` file streams remain readable transparently across downloads, inline previews, share links, and bulk ZIP exports.

---

## 3. Authenticated Verification Before Byte Release

To prevent unauthenticated partial plaintext release (CVE-style streaming-before-tag-verify pitfalls):
- `VerifiedFileDeliveryService` decrypts via `FileEncryptionService.decryptToTemporaryFile(...)` to an ephemeral temp file (`decrypted-uploads/`).
- AES-GCM authentication tag verification executes completely upon `CipherInputStream.close()` / `Cipher.doFinal()`. Any bit flip in ciphertext, IV, or wrapped DEK throws an exception and deletes the partial temp file immediately.
- If `sha256Hash` is recorded, the decrypted temporary file is hashed and verified with constant-time equality before any HTTP bytes are written (`422` on hash mismatch).

---

## 4. Key Storage & Non-Destructive Key Rotation

- **Key Directory Isolation:** `FileSystemKeyStorageProvider` manages `keys/` (excluded from Git via `.gitignore` and persisted as a dedicated Docker volume `/app/keys`). Keys are never serialized in API DTOs or logs.
- **TOTP Secret At-Rest Encryption:** `SecretEncryptionService` encrypts `users.two_factor_secret` and `users.pending_two_factor_secret` with dedicated key `totp-kek` using `AES/GCM/NoPadding` (`ENC:v1:<base64>`). Legacy plaintext secrets from prior installs remain readable and are safe to upgrade.
- **KEK Rotation (`POST /api/security/keys/rotate`):** `KeyManagementService` creates `kek-v(N+1)` as the new active KEK and re-wraps existing users' `wrappedDataKey` values atomically **without needing to re-encrypt large `.enc` files on disk**. Legacy `v1`/`v2` files stay intact and counted separately in `GET /api/security/keys/status`.
