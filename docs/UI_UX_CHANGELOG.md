# SecureVault — UI/UX & Responsive Design Changelog

**Date:** 2026-12-13  
**Files Modified:** `style.css`, `index.html`, `login.html`, `register.html`, `share-link.html`, `upload.html`, `friends.html`

---

## 1. Unified Design System & CSS Refactoring ([style.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/style.css))
- Consolidated stylesheet from 1,371 conflicting lines to a structured design system reusing standardized variables (`--bg`, `--sidebar`, `--surface`, `--surface-2`, `--surface-3`, `--line`, `--line-strong`, `--text`, `--muted`, `--muted-2`, `--green`, `--green-soft`, `--red`, `--shadow`).
- Removed conflicting legacy selectors (`.notification-container`, `.notification-button`, `.live-toast-stack`, `.live-toast`, `.toolbar-controls`, `.status-pill`, `.security-badge`, `.app-footer`, and old `.preview-modal-backdrop` rules).
- Removed the conflicting `@media (max-width: 640px)` rule that reset `.sidebar` to `position: relative; width: 100%;` while `transform: translateX(-100%)` was active.
- Standardized `.sidebar` as fixed desktop navigation (`264px`) and off-canvas slide-over drawer (`min(276px, 84vw)`) below `1024px` with `body.drawer-open` scroll locking.
- Fixed Preview Modal selectors (`.preview-modal`, `.preview-dialog`, `.preview-header`, `.preview-close`, `.preview-content`) and Notification UI selectors (`.notification-wrapper`, `.notification-bell`, `.notification-panel`, `.notification-title`, `.empty-notifications`).
- Added `.responsive-table` rules at `<= 767px` converting wide 5–8 column tables into stacked mobile cards using `data-label` attributes while keeping desktop tables intact.
- Added shared `.centered-page`, `.hero-card`, `.auth-shell`, `.password-field`, `.pw-toggle`, `.pw-rules`, `.public-share-card`, `.workspace-footer`, `.skip-link`, `:focus-visible`, and `prefers-reduced-motion` support.

---

## 2. Authentication, Landing & Share Link Portals
- **[index.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/index.html)**: Switched to `/style.css`, added skip link and landmark structure, aligned CTA wrapping down to `320px`.
- **[login.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/login.html)**: Switched to `/style.css`, added password visibility toggles (`aria-pressed`) on both Sign-In and Password Reset confirm forms, `role="status" aria-live="polite"` feedback, client empty-field guard, and button loading/disabled state handling.
- **[register.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/register.html)**: Switched to `/style.css`, added password Show/Hide toggle, live 5-rule strong-password checklist updating on input, and accessible feedback messages.
- **[share-link.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/share-link.html)**: Switched to `/style.css`, added password Show/Hide toggle, disabled button loading states during preview/download, blob URL cleanup on repeated previews, and error `role="alert"`.

---

## 3. Workspace SPA ([upload.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/upload.html)) & Friends Portal ([friends.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/friends.html))
- Fixed backend DTO field mismatches:
  - Security logs & file timelines now read `createdAt` (`SecurityLogResponse.createdAt`) rather than missing `timestamp`.
  - File versions now read `archivedAt` (`FileVersionResponse.archivedAt`) rather than missing `createdAt`.
  - Notifications & SSE live alerts derive readable titles and navigation views from `type` (`NotificationResponse.type`) instead of rendering `undefined` for missing `title`/`link`.
  - Folder chips & upload folder selector omit nonexistent `fileCount`.
  - Key status & rotation read `legacyEncryptedFiles` and `rotatedFilesCount` (`KeyManagementService`).
  - Analytics breakdown computes category percentages from `totalBytes / usedStorageBytes`.
- Replaced fragile `onclick="..."` string interpolations with clean DOM event delegation (`data-*` attributes and cache lookups).
- Added upload queue `Cancel` (including active XHR abort) and `Clear Done` controls, backdrop click-to-close on modals, `aria-expanded` toggles on drawer and notification bell, and consistent `credentials: "same-origin"` across fetches.
