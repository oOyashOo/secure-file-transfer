# SecureVault — UI/UX & Responsive Design Changelog

**Date:** 2026-12-13  
**Files Created:** [theme.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/theme.css), [ui.js](file:///d:/SFT/secure-file-transfer/src/main/resources/static/ui.js)  
**Files Modified:** [SecurityConfig.java](file:///d:/SFT/secure-file-transfer/src/main/java/com/yashsomani/secure_file_transfer/SecurityConfig.java), [style.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/style.css), [index.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/index.html), [login.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/login.html), [register.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/register.html), [share-link.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/share-link.html), [upload.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/upload.html), [friends.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/friends.html)

---

## 1. Centralized Design Tokens & Shared UI Kit
- **[theme.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/theme.css):** Centralized dual-theme token sets under `:root, [data-theme="dark"]` (`color-scheme: dark`) and `[data-theme="light"]` (`color-scheme: light`), including `--bg-base`, `--bg-surface`, `--bg-elevated`, `--border`, `--border-strong`, `--text-primary`, `--text-secondary`, `--text-muted`, `--primary`, `--primary-2`, `--primary-glow`, `--accent-cream`, `--success`, `--info`, `--warning`, `--danger`, `--badge-*`, `--headline-gradient`, `--shadow-card`, `--glow-orb-1`/`--glow-orb-2`, `--grid-dot`, and light WCAG AA contrast pairs.
- **[ui.js](file:///d:/SFT/secure-file-transfer/src/main/resources/static/ui.js):** Shared `window.SVUI` helper exposing Lucide-style icons, eased stat count-ups, SVG expiry rings, pointer spotlights, scroll reveals, plus `SVUI.theme` (`localStorage` persistence wrapped in `try/catch`, live `prefers-color-scheme` system listener, `<meta name="theme-color">` sync, animated Sun/Moon `.theme-toggle-btn`, View Transitions API circular `clip-path` expansion from button center with 300ms transition fallback and `prefers-reduced-motion` guard).
- **Zero-flash & zero-literal CSS:** Converted all remaining hard-coded CSS color literals to tokens, added synchronous pre-paint `<head>` theme initialization script across all 6 HTML pages, and mounted `[data-theme-toggle-slot]` controls in navbars, landing mobile drawer, auth card headers, and workspace topbars.
- **[SecurityConfig.java](file:///d:/SFT/secure-file-transfer/src/main/java/com/yashsomani/secure_file_transfer/SecurityConfig.java):** Permitted static public delivery of `/theme.css` and `/ui.js` alongside `/style.css`.

---

## 2. Global Dark Glassmorphism Layout & UI Kit ([style.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/style.css))
- Ambient architectural backdrop combining faint dot-grid geometry, subtle SVG fractal noise, and dual soft ambient violet + amber radial orbs.
- Sticky glass topbar & navbar, off-canvas mobile drawer (`visibility: hidden; pointer-events: none;` when closed to exclude hidden items from focus/bounds), responsive topbar wrapping (`flex: 1 1 0`), and `.responsive-table` mobile cards (`<= 767px`).
- Global component kit: primary luminous gradient buttons with `.is-loading` shimmer, secondary/ghost/danger/amber buttons, floating label inputs (`.float-field`), toggle switches, segmented expiry controls (`.segmented-control`), download-limit stepper (`.stepper`), `.spotlight-card` hover border highlights, celebration modal checkmark SVG draw (`.celebration-ring`, `.check-draw-svg`), error shake animation (`.shake`), and full `prefers-reduced-motion` support.

---

## 3. Screen-by-Screen Redesigns
- **[index.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/index.html):** Sticky glass navbar with mobile drawer, hero section with gradient keyword highlight and floating animated glass vault card (`AES-256-GCM DEK`, `SHA-256 Verified`), trust badges row, 3-step How It Works cards, 6-card Security Architecture grid, and minimal footer with interactive modal security/privacy dialogs.
- **[upload.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/upload.html):**
  - Integrated drag-and-drop upload queue showing per-file type icons, speed/ETA telemetry, pause/resume (chunked files > 5 MB), cancel, retry, and batch progress summary.
  - One-click **Send Securely** workflow that automatically encrypts and uploads queued files when no existing vault item is selected, applies password toggle, segmented expiry selector (`1h`, `24h`, `7d`, `Never`, `Custom`), view/download mode, download-limit stepper, and recipient invite note.
  - **Success / Share Celebration Modal** with animated SVG checkmark draw, live ticking expiry countdown ring badge, QR code SVG, mono-font share link copy button + toast confirmation, and direct download page opener.
  - Animated count-up metrics on Dashboard plus matching dark glass styling across My Vault, Shared With Me, Shared Links & Grants, Storage Analytics, Security Center, Notifications, and Settings.
- **[share-link.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/share-link.html):** Centered glass download portal featuring object icon badge, mono filename, live ticking expiry countdown ring, AES-256-GCM & permission pills, password show/hide toggle with `.shake` feedback on invalid password, inline download progress indicator, inline text/image/PDF preview, and clean expired/invalid states.
- **[login.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/login.html) & [register.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/register.html):** Split authentication screens with cryptographic left pane, glass right card with floating labels, show/hide toggles, 2FA/recovery & password reset flows, and real-time 5-bar password strength meter + 5-rule live checklist.
- **[friends.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/friends.html):** Harmonized dark violet/amber workspace shell, synced sidebar gear SVG icon, collaborator search, incoming/sent request cards, and quick `Send File` handoff into `/upload.html#upload`.

---

## 4. Unified Motion System & 60fps Performance Optimization
- **Single Motion Tokens ([theme.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/theme.css)):** Consolidated all CSS transitions and JS animation constants onto `--dur-instant: 100ms`, `--dur-fast: 180ms`, `--dur-base: 240ms`, `--dur-slow: 400ms`, `--dur-theme: 350ms`, `--ease-out: cubic-bezier(0.22, 1, 0.36, 1)`, `--ease-in-out: cubic-bezier(0.65, 0, 0.35, 1)`, and `--stagger: 40ms` (capped at `5` items), paired with Light-mode `--primary-border`.
- **Unified Component Classes ([style.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/style.css)):** Standardized `.glow-card` (`translateY(-4px)` hover lift, `@property --angle` border trace paused off-hover with static fallback, removed `.featured-trace` per-card exception), `.btn-primary`/`.btn-secondary`/`.btn-ghost` (`180ms` hover, `100ms` `:active`), `.link` (`scaleX` underline), `.input`, `.icon-tile`, `.badge`/`.chip`, and `.row-hover`. Removed all hover/focus delays, `transition: all`, and global `*` transition rules.
- **Entrance, Latency & Compositor Fixes ([ui.js](file:///d:/SFT/secure-file-transfer/src/main/resources/static/ui.js), HTML pages):**
  - Unified `.reveal` entrance (`opacity` + `translateY(16px)` over `var(--dur-slow)`) with `--i` stagger capped at `5` (`max 200ms`) and automatic `.reveal-settled` reset (`0ms` delay, `180ms` hover transition) via `transitionend` + deterministic timeout fallback.
  - Eliminated artificial `setTimeout` auth/UI delays (`login.html`, `register.html`, `upload.html`) and replaced plain-text table loading rows with `.skeleton-line` placeholders.
  - Restricted `backdrop-filter` (`<= 14px` desktop, `8px` mobile) to navbars, hero card, and modals; replaced heavy `blur(78px)` orb filters with lightweight `radial-gradient` layers paused when off-screen or tab-hidden; animated progress bars with `transform: scaleX(...)`; throttled pointer tilt/spotlight/parallax handlers with `requestAnimationFrame` (`will-change` only during active hover).
