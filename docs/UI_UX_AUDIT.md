# SecureVault — Complete UI/UX, Responsive & JavaScript Audit

**Audit Date:** 2026-12-13  
**Scope:** `src/main/resources/static/` (`index.html`, `login.html`, `register.html`, `share-link.html`, `upload.html`, `friends.html`, `style.css`)

---

## 1. Critical Layout, CSS & Responsive Defects

| Severity | Issue | Root Cause Location | Planned Fix |
|---|---|---|---|
| **Critical** | **File Preview Modal renders unstyled at bottom of document** | `upload.html` uses `#filePreviewModal.preview-modal`, `.preview-dialog`, `.preview-header`, `.preview-close`, `.preview-content`; `style.css` instead styled `.preview-modal-backdrop`, `.preview-modal`, `.preview-modal-header`, `.preview-modal-body` — complete class-name mismatch, plus `.preview-close` is unstyled across both `upload.html` and `friends.html`. | Standardize clean modal/preview CSS rules matching `.preview-modal`, `.preview-dialog`, `.preview-header`, `.preview-close`, `.preview-content` with high z-index, backdrop blur, dark scrollbars, and responsive sizing at 320px+. |
| **Critical** | **Conflicting mobile sidebar rules (`<=640px` vs `<=900px`)** | `style.css` line 173 (`@media (max-width: 640px)`) sets `.sidebar { position: relative; width: 100%; }` and `.side-nav { display: flex; overflow-x: auto; }`, while line 1332 (`@media (max-width: 900px)`) sets `transform: translateX(-100%)` without resetting `position: fixed; width: min(280px, 84vw);`. On phones (`<=640px`), the hidden drawer still reserves vertical document height at the top as a huge blank void. | Consolidate sidebar responsive behavior cleanly: fixed off-canvas drawer (`position: fixed; width: min(272px, 85vw); height: 100dvh;`) on `<= 1023px` (tablets & phones), collapsible backdrop overlay, body scroll lock while open, and clean reset of legacy `<=640px` overrides. |
| **Critical** | **Notification Bell button & dropdown selector mismatch** | `upload.html` and `friends.html` render `<div class="notification-wrapper"><button class="notification-bell">`, while `style.css` styled `.notification-container` / `.notification-button`, leaving `#notificationBtn` with unstyled browser-default chrome, unanchored `notification-wrapper`, and unstyled `.notification-title` / `.empty-notifications`. | Cleanly style `.notification-wrapper`, `.notification-bell`, `.notification-panel`, `.notification-title`, and `.empty-notifications`, plus mobile viewport-fitted fixed panel (`left: 12px; right: 12px;`) so it never clips or overflows 320px screens. |
| **High** | **Duplicate / obsolete CSS rules & missing `.workspace-footer` styling** | Legacy rules (`.live-toast-stack`, `.live-toast`, `.toolbar-controls`, `.status-pill`, `.security-badge`, `.app-footer`) duplicate newer `.toast-stack` / `.badge-pill` / `.file-toolbar` rules; `.workspace-footer` has zero styling. | Refactor `style.css` cleanly: remove unreferenced legacy duplicate blocks, unify token variables, add `.workspace-footer` responsive flex layout, and ensure `select`/`textarea` inherit typography and `color-scheme: dark`. |
| **High** | **Mobile horizontal overflow on 8-column tables & wide action groups** | `.data-table { min-width: 760px }` inside `.table-wrap` forces scrolling on `320px–768px` screens for `My Files`, `Shared With Me`, `Shared By Me`, and `Security Logs`; topbar / upload / auth actions lack tight wrapping at `320px`. | On `<= 768px`, keep `overflow-x: auto` safely contained with `min-width: 0` on parents, auto-switch `My Files` to mobile-friendly cards or transform data tables into clean stacked responsive cards (via `data-label`), and stack compose grids cleanly down to `320px`. |
| **Medium** | **Inline CSS duplication across standalone auth & landing pages** | `index.html`, `login.html`, `register.html`, and `share-link.html` duplicate slightly mismatched CSS tokens (`--bg: #070c09` vs `#080d0a`, mismatched border radii/heights), lack password visibility toggles, and lack shared `:focus-visible` accessibility outlines. | Unify design tokens across all 6 HTML pages, extract/share core variables consistently, add password show/hide toggles, live strong-password meter on registration/reset, and consistent `>=44px` touch targets. |

---

## 2. JavaScript Runtime, Security & Backend DTO Contract Bugs

| Severity | Page / Function | Bug Identified | Fix |
|---|---|---|---|
| **High** | `upload.html` (`loadDashboard`, `openTimelineModal`, `loadSecurityLogs`) | Reads `a.timestamp` / `e.timestamp` / `l.timestamp`, whereas `SecurityLogResponse.java` serializes `createdAt` -> every activity & audit timestamp displays `"-"`. | Switch all reads to `createdAt`. |
| **High** | `upload.html` & `friends.html` (`loadNotificationsDropdown`, `loadNotificationsCenter`, SSE listener) | Reads `n.title` and `n.link`, whereas `NotificationResponse.java` serializes `{id, type, message, read, createdAt}` -> renders blank titles in UI and `"undefined: ..."` in live SSE toasts! | Derive readable titles & navigation routes from `n.type` (e.g., `FILE_SHARED`, `FRIEND_REQUEST`), style `.notification-type-tag`, and clean toast formatting. |
| **High** | `upload.html` (`renderFolderBar`, `loadFolders`) | Reads `f.fileCount`, whereas `FolderResponse.java` does not include `fileCount` -> renders `"FolderName (undefined)"`. | Render folder name cleanly (`escapeHtml(f.name)`) without `undefined`. |
| **High** | `upload.html` (`openVersionsModal`) | Reads `v.createdAt`, whereas `FileVersionResponse.java` serializes `archivedAt` -> shows `"-"`. | Use `v.archivedAt`. |
| **High** | `upload.html` (`loadKeyAndScannerStatus`, `confirmRotateKeys`, `loadStorageAnalytics`) | Reads `keys.legacyFiles` instead of `KeyManagementService`'s `legacyEncryptedFiles`; reads `res.reWrappedFiles` instead of `rotatedFilesCount`; reads `b.percentage` (not returned by `StorageCategoryBreakdown`) -> shows `0` / `undefined` / `0.0%`. | Read `legacyEncryptedFiles`, `rotatedFilesCount`, and compute category % client-side (`usedStorageBytes > 0 ? (b.totalBytes / usedStorageBytes) * 100 : 0`). |
| **Medium** | `upload.html` & `friends.html` (HTML `onclick="..."` string interpolation) | Filenames, folder names, or usernames containing double quotes (`"`) or HTML entities break inline `onclick="fn('${escapeJs(...)}')"`. | Use `data-file-id` / `data-share-id` / cache lookups and delegated event listeners with zero raw string interpolation in `onclick` attributes. |
| **Medium** | `upload.html` (`processUploadQueue`) | No cancel option for queued files; batch cancel/clear queue button missing; `uploadQueue` grows unbounded after uploads finish. | Add queue item remove (`Cancel`), `"Clear Completed"` control, keyboard activation (`Enter`/`Space`) on drop zone, and proper status updates. |
| **Medium** | Mobile drawer & Modal UX (`upload.html`, `friends.html`) | Opening mobile sidebar does not lock `body` scroll or update `aria-expanded`; clicking modal backdrop doesn't close dialogs; focus is not managed cleanly on modal open/close. | Add `body.drawer-open` scroll lock, `aria-expanded` toggle, backdrop click-to-close, `Escape` closing dropdown + drawer + modals cleanly, and focus management. |

---

## 3. Accessibility Audit (WCAG 2.2 AA Gaps)

- Missing `:focus-visible` high-contrast emerald outline across buttons, links, inputs, and checkboxes.
- Missing `role="dialog" aria-modal="true" aria-labelledby="..."` on `#filePreviewModal` and `#svModalBackdrop`.
- Missing `aria-expanded` / `aria-controls` on `#notificationBtn` and `.mobile-menu-btn`.
- Missing skip-to-content link and `aria-live="polite"` on auth/status containers (`#loginMessage`, `#registerMessage`, `#fileMeta`).
- Drop zone lacks keyboard `role="button" tabindex="0"` activation, and form controls lack clear `aria-describedby` hints.
- Small touch targets (`< 40px`) in data tables and notification headers on touch viewports.
