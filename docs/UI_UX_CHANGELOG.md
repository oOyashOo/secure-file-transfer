# SecureVault — UI/UX & Responsive Design Changelog

**Date:** 2026-12-13  
**Files Created:** [theme.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/theme.css), [ui.js](file:///d:/SFT/secure-file-transfer/src/main/resources/static/ui.js)  
**Files Modified:** [SecurityConfig.java](file:///d:/SFT/secure-file-transfer/src/main/java/com/yashsomani/secure_file_transfer/SecurityConfig.java), [style.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/style.css), [index.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/index.html), [login.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/login.html), [register.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/register.html), [share-link.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/share-link.html), [upload.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/upload.html), [friends.html](file:///d:/SFT/secure-file-transfer/src/main/resources/static/friends.html)

---

## 1. Centralized Design Tokens & Shared UI Kit
- **[theme.css](file:///d:/SFT/secure-file-transfer/src/main/resources/static/theme.css):** Centralized theme tokens implementing the dark obsidian canvas (`--bg-base: #0A0C10`, `--bg-surface: #11141B`, `--bg-elevated: #181C26`), electric violet primary gradient (`--primary: #7C5CFF` to `--primary-end: #4F8CFF`), warm cream/amber highlight accent (`--accent: #FFD9A0`), semantic status colors (`--success: #2DD4A0`, `--warning: #FFB020`, `--danger: #FF5C7A`, `--info: #4F8CFF`), Google Fonts stacks (`--font-display: 'Space Grotesk'`, `--font-sans: 'Inter'`, `--font-mono: 'JetBrains Mono'`), 8px spacing scale, `12px` / `20px` / pill radii, layered glass borders, glow shadows, and motion curves.
- **[ui.js](file:///d:/SFT/secure-file-transfer/src/main/resources/static/ui.js):** Shared `window.SVUI` helper exposing Lucide-style crisp vector icons (`icon`, `fileTypeIcon`), eased dashboard stat count-ups (`animateCount`), SVG expiry ring generators & countdown formatters (`formatCountdownRing`, `buildCountdownRingSvg`), subtle mouse spotlight tracking (`bindSpotlightCards`), and `IntersectionObserver` scroll-reveal transitions (`initScrollReveal`).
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
