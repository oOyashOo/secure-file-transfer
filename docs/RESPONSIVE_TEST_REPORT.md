# SecureVault — Responsive & Dual-Theme Verification Report

**Test Date:** 2026-12-13  
**Environment:** Headless Google Chrome (`--headless=new` via Chrome DevTools Protocol WebSocket) against live Spring Boot server + MySQL (`localhost:8098`), plus offline full Maven test suite.  
**Automated Dual-Theme Matrix Execution:** `87` layout/overflow checks across `Dark` and `Light` modes (`360x800`, `768x1024`, `1440x900`) on all `6` pages and all `9` workspace sub-views (in addition to `141 / 141` extended `320px–1920px` baseline checks).

---

## 1. Viewport & Theme Matrix (`360px`, `768px`, `1440px` — Light & Dark)

| Page / View | Themes & Viewports Tested | Result |
|---|---|---|
| `/index.html` | Dark + Light @ `360x800`, `768x1024`, `1440x900` | **6 / 6 PASS** |
| `/login.html` | Dark + Light @ `360x800`, `768x1024`, `1440x900` | **6 / 6 PASS** |
| `/register.html` | Dark + Light @ `360x800`, `768x1024`, `1440x900` | **6 / 6 PASS** |
| `/share-link.html` | Dark + Light @ `360x800`, `768x1024`, `1440x900` (+ active token in Light) | **9 / 9 PASS** |
| `/upload.html` (`9` views) | Dark + Light @ `360x800`, `768x1024`, `1440x900` | **54 / 54 PASS** |
| `/friends.html` | Dark + Light @ `360x800`, `768x1024`, `1440x900` | **6 / 6 PASS** |

**Total Automated Checks:** `87 / 87` passed (`OVERFLOW_FAILURES=0`, `CONSOLE_ERRORS=[]`, `RUNTIME_EXCEPTIONS=[]`, `HTTP_5XX=[]`).

---

## 2. Theme Toggle & Runtime Checks

- **Initial Default Theme (`/index.html`):** Applied `data-theme="dark"`, `<meta name="theme-color" content="#0A0B12">`, `aria-label="Switch to light theme"`, `aria-pressed="false"`, `body` background `rgb(10, 11, 18)`.
- **Animated Toggle Transition:** Clicking navbar `.theme-toggle-btn` switched to `data-theme="light"`, persisted `localStorage.getItem("theme") === "light"`, updated `<meta name="theme-color" content="#F6F5FB">`, updated `aria-label="Switch to dark theme"` / `aria-pressed="true"`, and transitioned `body` background to `rgb(246, 245, 251)`.
- **Screenshots Visually Inspected:** Dark & Light Landing (`1440px`, `360px`), Light Login/Register (`1440px`), Light Dashboard (`1440px`), Light Upload & Share Celebration Modal (`1440px`, `768px`, `360px`), Light Download Portal (`1440px`), and Light Friends (`1440px`).
- **Backend Regression Suite (`.\mvnw.cmd test -o "-Daether.syncContext.named.factory=noop"`):** `Tests run: 41, Failures: 0, Errors: 0, Skipped: 0`.

---

## 3. Unified Motion & 4x CPU Throttling Audit (Post-Standardization)

- **Dual-Theme Layout Matrix (`/index.html`, `/login.html`, `/register.html`, `/share-link.html`, `/upload.html` 9 views, `/friends.html` across `360x800`, `768x1024`, `1440x900`):** `84 / 84 PASS` (`OVERFLOW_FAILURES=0`, `CONSOLE_ERRORS=[]`, `RUNTIME_EXCEPTIONS=[]`, `HTTP_5XX=[]`).
- **Settled Hover Token Consistency (Headless Chrome `getComputedStyle` Audit):**
  - Public Landing (`/index.html`): `.feature-card`, `.step-card`, `.hero-grid`, `.btn-primary`, `.btn-secondary`, `.nav-underline`, `.badge-pill`, `.feature-icon-box`, `.theme-toggle-btn` all reported `0.18s` transition duration, `0s` transition delay, `cubic-bezier(0.22, 1, 0.36, 1)` easing, and `revealSettled: true` on cards.
  - Workspace (`/upload.html`): `.nav-link`, `.stat-card`, `.glass-card`, `.button-primary`, `.button-secondary`, `.sv-input` all reported `0.18s` transition duration, `0s` transition delay, and `revealSettled: true` on `.stat-card`.
- **4x CPU Throttling (`Emulation.setCPUThrottlingRate(4)` under `--disable-gpu`):**
  - `.glow-card` pointer hover + tilt + spotlight: `40 frames`, `avgFps: 60`, `maxFrameMs: 16.8`, `janky: 0`.
  - Scroll + sticky auto-hide navbar + `scaleX` progress bar: `33 frames`, `avgFps: 54`, `maxFrameMs: 33.4`, `janky: 1`.
  - `startViewTransition` circular theme switch (`--dur-theme: 350ms`): completed cleanly (`switchedToLight: true`, `maxFrameMs: 116.7ms` software rasterizer snapshot under `--disable-gpu`).
- **Motion & Pipeline Checks:** Headline decode (`cryptographic calm.`), `Ctrl+K` Command Palette filter, immediate post-register redirect (`/login.html?registered=1`), default-muted UI sounds (`soundDefaultOff: true`), 3-stage transfer pipeline (`doneSteps: 3`), SVG checkmark + confetti burst (`hasConfetti: 10`), and copy button morph (`Copied`) verified end-to-end.
