/* ==========================================================================
   SecureVault Unified UI Kit & 60fps Motion Engine (ui.js)
   Single timing system driven by theme.css tokens (--dur-*, --ease-*, --stagger).
   ========================================================================== */

(function () {
  const MOTION = Object.freeze({
    durInstant: 100,
    durFast: 180,
    durBase: 240,
    durSlow: 400,
    durTheme: 350,
    stagger: 40
  });

  const prefersReducedMotion = () =>
    Boolean(window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  const isFinePointer = () =>
    Boolean(window.matchMedia && window.matchMedia("(hover: hover) and (pointer: fine)").matches);

  const ICONS = {
    shield: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg>',
    lock: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>',
    upload: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>',
    download: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>',
    file: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>',
    image: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/></svg>',
    pdf: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><path d="M8 13h8"/><path d="M8 17h5"/></svg>',
    code: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>',
    archive: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polyline points="21 8 21 21 3 21 3 8"/><rect x="1" y="3" width="22" height="5"/><line x1="10" y1="12" x2="14" y2="12"/></svg>',
    copy: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>',
    qr: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/><path d="M14 14h3v3h-3z"/><path d="M17 17h4v4h-4z"/></svg>',
    bell: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>',
    users: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>',
    clock: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>',
    key: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="m21 2-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0 3 3L22 7l-3-3m-3.5 3.5L19 4"/></svg>',
    folder: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>',
    chart: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    grid: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/></svg>',
    eye: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>',
    trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>',
    share: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>',
    check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>',
    zap: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>',
    search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>'
  };

  function icon(name, cls = "sv-icon") {
    return `<span class="${cls}" aria-hidden="true">${ICONS[name] || ICONS.file}</span>`;
  }

  function fileTypeIcon(contentType, filename) {
    const ct = String(contentType || "").toLowerCase();
    const fn = String(filename || "").toLowerCase();
    if (ct.startsWith("image/") || /\.(png|jpe?g|gif|webp|bmp|svg)$/.test(fn)) return icon("image", "sv-icon sv-icon-file");
    if (ct === "application/pdf" || fn.endsWith(".pdf")) return icon("pdf", "sv-icon sv-icon-file");
    if (ct.includes("zip") || /\.(zip|tar|gz|7z|rar)$/.test(fn)) return icon("archive", "sv-icon sv-icon-file");
    if (ct.startsWith("text/") || /\.(txt|md|json|csv|xml|yaml|yml|java|py|js|ts|html|css|sql)$/.test(fn)) return icon("code", "sv-icon sv-icon-file");
    return icon("file", "sv-icon sv-icon-file");
  }

  /* ===== Haptics & Optional Web Audio Feedback (OFF by default) ===== */
  const SOUND_KEY = "sv_ui_sounds";
  let audioCtx = null;

  function isSoundEnabled() {
    try { return window.localStorage.getItem(SOUND_KEY) === "on"; } catch (_) { return false; }
  }

  function setSoundEnabled(enabled) {
    try { window.localStorage.setItem(SOUND_KEY, enabled ? "on" : "off"); } catch (_) {}
  }

  function playUiTone(kind) {
    if (!isSoundEnabled() || prefersReducedMotion()) return;
    try {
      const Ctx = window.AudioContext || window.webkitAudioContext;
      if (!Ctx) return;
      if (!audioCtx) audioCtx = new Ctx();
      if (audioCtx.state === "suspended") audioCtx.resume().catch(() => {});

      const now = audioCtx.currentTime;
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      osc.type = "sine";
      if (kind === "error") {
        osc.frequency.setValueAtTime(240, now);
        osc.frequency.exponentialRampToValueAtTime(160, now + 0.14);
        gain.gain.setValueAtTime(0.05, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.16);
      } else {
        osc.frequency.setValueAtTime(587.33, now);
        osc.frequency.setValueAtTime(880, now + 0.06);
        gain.gain.setValueAtTime(0.04, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.18);
      }
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start(now);
      osc.stop(now + 0.2);
    } catch (_) {}
  }

  function feedback(kind) {
    if (typeof navigator !== "undefined" && typeof navigator.vibrate === "function" && !prefersReducedMotion()) {
      try { navigator.vibrate(kind === "error" ? [18, 45, 18] : 12); } catch (_) {}
    }
    playUiTone(kind);
  }

  /* ===== Count-Up, Countdown Ring & Confetti Glow ===== */
  function animateCount(el, target, formatter) {
    if (!el) return;
    const end = Number(target || 0);
    if (prefersReducedMotion() || end === 0) {
      el.textContent = formatter ? formatter(end) : String(end);
      return;
    }
    const duration = 360;
    const startTs = performance.now();
    function step(now) {
      const p = Math.min(1, (now - startTs) / duration);
      const eased = 1 - Math.pow(1 - p, 3);
      const current = Math.round(end * eased);
      el.textContent = formatter ? formatter(current) : String(current);
      if (p < 1) requestAnimationFrame(step);
    }
    requestAnimationFrame(step);
  }

  function formatCountdownRing(expiresAtIso, createdAtIso) {
    if (!expiresAtIso) return { label: "Never expires", pct: 100, expired: false };
    const exp = new Date(expiresAtIso).getTime();
    const diff = exp - Date.now();
    if (diff <= 0) return { label: "Expired", pct: 0, expired: true };
    const start = createdAtIso ? new Date(createdAtIso).getTime() : (exp - 24 * 3600 * 1000);
    const total = Math.max(60 * 1000, exp - start);
    const pct = Math.max(4, Math.min(100, (diff / total) * 100));
    const hrs = Math.floor(diff / 3600000);
    const mins = Math.floor((diff % 3600000) / 60000);
    const secs = Math.floor((diff % 60000) / 1000);
    const label = hrs >= 24
      ? `${Math.floor(hrs / 24)}d ${hrs % 24}h left`
      : (hrs > 0 ? `${hrs}h ${mins}m left` : `${mins}m ${secs}s left`);
    return { label, pct, expired: false };
  }

  function buildCountdownRingSvg(pct, expired) {
    const r = 18;
    const c = 2 * Math.PI * r;
    const offset = c * (1 - Math.max(0, Math.min(100, pct)) / 100);
    const stroke = expired ? "var(--danger)" : (pct < 20 ? "var(--warning)" : "var(--success)");
    return `<svg class="countdown-ring-svg" viewBox="0 0 44 44" aria-hidden="true">
      <circle cx="22" cy="22" r="${r}" fill="none" stroke="var(--border-strong)" stroke-width="3.5"/>
      <circle cx="22" cy="22" r="${r}" fill="none" stroke="${stroke}" stroke-width="3.5" stroke-linecap="round"
        stroke-dasharray="${c.toFixed(2)}" stroke-dashoffset="${offset.toFixed(2)}"
        transform="rotate(-90 22 22)"/>
    </svg>`;
  }

  function buildConfettiBurstHtml() {
    if (prefersReducedMotion()) return "";
    const angles = [0, 36, 72, 108, 144, 180, 216, 252, 288, 324];
    return `<div class="confetti-burst" aria-hidden="true">` +
      angles.map((deg, idx) => {
        const dist = 42 + (idx % 3) * 12;
        const tone = idx % 3 === 0 ? "var(--primary)" : (idx % 3 === 1 ? "var(--success)" : "var(--accent-cream)");
        return `<span class="confetti-dot" style="--deg:${deg}deg;--dist:${dist}px;--tone:${tone};"></span>`;
      }).join("") +
    `</div>`;
  }

  let scrollActiveUntil = 0;
  let cachedMaxScroll = 1;
  let refreshScrollBoundsFn = () => {};
  const isActivelyScrolling = () => performance.now() < scrollActiveUntil;

  /* ===== Scroll Progress, Ambient Off-Screen/Visibility Pause & Passive Scroll ===== */
  function initScrollProgressAndNavbar() {
    let bar = document.getElementById("svScrollProgress");
    if (!bar) {
      bar = document.createElement("div");
      bar.id = "svScrollProgress";
      bar.className = "sv-scroll-progress";
      bar.setAttribute("aria-hidden", "true");
      document.body.prepend(bar);
    }

    const nav = document.querySelector(".site-nav");
    let lastY = window.scrollY || 0;
    let ticking = false;

    const recomputeBounds = () => {
      cachedMaxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
    };
    refreshScrollBoundsFn = recomputeBounds;
    recomputeBounds();

    window.addEventListener("resize", recomputeBounds, { passive: true });
    window.addEventListener("load", recomputeBounds, { passive: true });
    if ("ResizeObserver" in window) {
      const ro = new ResizeObserver(recomputeBounds);
      ro.observe(document.documentElement);
      ro.observe(document.body);
    }

    function update() {
      ticking = false;
      const y = window.scrollY || 0;
      const pct = Math.max(0, Math.min(1, y / cachedMaxScroll));
      bar.style.transform = `translateZ(0) scaleX(${pct.toFixed(4)})`;

      const bottomNav = document.getElementById("mobileBottomNav");
      const scrollingDown = y > 120 && y > lastY + 4 && !document.body.classList.contains("drawer-open");
      const scrollingUp = y < lastY - 3 || y <= 60;
      if (nav) {
        nav.classList.toggle("nav-scrolled", y > 18);
        if (scrollingDown) {
          nav.classList.add("nav-hidden");
        } else if (scrollingUp) {
          nav.classList.remove("nav-hidden");
        }
      }
      if (bottomNav) {
        if (scrollingDown) bottomNav.classList.add("nav-hidden");
        else if (scrollingUp) bottomNav.classList.remove("nav-hidden");
      }
      lastY = y;
    }

    window.addEventListener("scroll", () => {
      scrollActiveUntil = performance.now() + 140;
      if (!ticking) {
        ticking = true;
        requestAnimationFrame(update);
      }
    }, { passive: true });
    update();
  }

  function initAmbientLifecycle() {
    document.addEventListener("visibilitychange", () => {
      document.body.classList.toggle("tab-hidden", document.hidden);
    });

    if ("IntersectionObserver" in window) {
      const stageIo = new IntersectionObserver((entries) => {
        entries.forEach((entry) => {
          entry.target.classList.toggle("ambient-paused", !entry.isIntersecting);
        });
      }, { threshold: 0.01 });
      document.querySelectorAll(".ambient-stage").forEach((stage) => stageIo.observe(stage));

      const loopIo = new IntersectionObserver((entries) => {
        entries.forEach((entry) => {
          entry.target.classList.toggle("sv-offscreen", !entry.isIntersecting);
        });
      }, { rootMargin: "100px 0px", threshold: 0.01 });
      document.querySelectorAll(".button-primary, .btn-primary, .progress-fill, .skeleton-line, .drop-zone")
        .forEach((el) => loopIo.observe(el));
    }
  }

  function initInertialScroll() {
    // Native compositor wheel & touch scrolling stays 100% unblocked; only handle smooth internal anchor jumps
    document.addEventListener("click", (e) => {
      const anchor = e.target.closest('a[href^="#"]');
      if (!anchor || e.defaultPrevented) return;
      const href = anchor.getAttribute("href");
      if (!href || href.length < 2) return;
      const target = document.getElementById(href.slice(1));
      if (!target) return;
      e.preventDefault();
      target.scrollIntoView({
        behavior: prefersReducedMotion() ? "auto" : "smooth",
        block: "start"
      });
    });
  }

  /* ===== Page Transitions (never block > 120ms) ===== */
  function initPageTransitions() {
    window.addEventListener("pageshow", () => {
      document.body.classList.remove("sv-page-leaving");
    });

    if (document.body.classList.contains("workspace-page")) return;
    if (prefersReducedMotion()) return;
    document.addEventListener("click", (e) => {
      const a = e.target.closest("a[href]");
      if (!a || e.defaultPrevented) return;
      if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey || e.button !== 0) return;
      if (a.target === "_blank" || a.hasAttribute("download")) return;
      const href = a.getAttribute("href");
      if (!href || href.startsWith("#") || href.startsWith("javascript:") || href.startsWith("mailto:")) return;
      try {
        const dest = new URL(href, window.location.href);
        if (dest.origin !== window.location.origin) return;
        if (dest.pathname === window.location.pathname && dest.search === window.location.search) return;
        e.preventDefault();
        document.body.classList.add("sv-page-leaving");
        window.setTimeout(() => { window.location.href = dest.href; }, 110);
      } catch (_) {}
    });
  }

  /* ===== Hero Headline Decode (once) & rAF-throttled Chip Parallax ===== */
  function initHeadlineDecode() {
    const targets = document.querySelectorAll("[data-decode]");
    if (!targets.length || prefersReducedMotion()) return;

    const charset = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!#$%&*";
    targets.forEach((el) => {
      if (el.dataset.decoded === "1") return;
      el.dataset.decoded = "1";
      const finalText = (el.dataset.decode || el.textContent || "").trim();
      if (!finalText) return;

      const duration = 760;
      const start = performance.now();
      function frame(now) {
        const p = Math.min(1, (now - start) / duration);
        const lockedCount = Math.floor(p * finalText.length);
        let out = "";
        for (let i = 0; i < finalText.length; i++) {
          const ch = finalText[i];
          out += (ch === " " || ch === "." || i < lockedCount)
            ? ch
            : charset[(Math.floor((now / 36) + i * 7) % charset.length)];
        }
        el.textContent = out;
        if (p < 1) requestAnimationFrame(frame);
        else el.textContent = finalText;
      }
      requestAnimationFrame(frame);
    });
  }

  function initHeroParallax() {
    if (prefersReducedMotion() || !isFinePointer()) return;
    const stage = document.querySelector(".hero-grid");
    const chips = stage ? Array.from(stage.querySelectorAll(".vault-float-chip[data-depth]")) : [];
    if (!stage || !chips.length) return;

    let rafPending = false;
    let lastX = 0;
    let lastY = 0;

    stage.addEventListener("pointerenter", () => {
      chips.forEach((c) => { c.style.willChange = "translate"; });
    }, { passive: true });

    stage.addEventListener("pointermove", (e) => {
      if (isActivelyScrolling()) return;
      lastX = e.clientX;
      lastY = e.clientY;
      if (rafPending) return;
      rafPending = true;
      requestAnimationFrame(() => {
        rafPending = false;
        const r = stage.getBoundingClientRect();
        const nx = ((lastX - r.left) / Math.max(1, r.width)) - 0.5;
        const ny = ((lastY - r.top) / Math.max(1, r.height)) - 0.5;
        chips.forEach((chip) => {
          const depth = Number(chip.dataset.depth || 16);
          chip.style.setProperty("--px", (nx * depth).toFixed(1) + "px");
          chip.style.setProperty("--py", (ny * depth).toFixed(1) + "px");
        });
      });
    }, { passive: true });

    stage.addEventListener("pointerleave", () => {
      chips.forEach((c) => {
        c.style.setProperty("--px", "0px");
        c.style.setProperty("--py", "0px");
        c.style.willChange = "auto";
      });
    }, { passive: true });
  }

  /* ===== Unified Card Effects (.glow-card tilt + spotlight via rAF), Magnetic CTA & Ripples ===== */
  function bindInteractiveCardsAndButtons(root = document) {
    if (!isFinePointer() || prefersReducedMotion()) return;
    const canTilt = true;

    root.querySelectorAll(".glow-card, .glass-card, .content-card, .feature-card, .step-card, .stat-card, .file-card").forEach((card) => {
      if (card.dataset.spotlightBound) return;
      card.dataset.spotlightBound = "1";
      const tiltEnabled = canTilt && !card.classList.contains("no-tilt");

      let rafId = null;
      let px = 0;
      let py = 0;

      card.addEventListener("pointerenter", () => {
        if (tiltEnabled) card.style.willChange = "transform";
      }, { passive: true });

      card.addEventListener("pointermove", (e) => {
        if (isActivelyScrolling()) return;
        px = e.clientX;
        py = e.clientY;
        if (rafId) return;
        rafId = requestAnimationFrame(() => {
          rafId = null;
          const rect = card.getBoundingClientRect();
          if (rect.width <= 0 || rect.height <= 0) return;
          const x = px - rect.left;
          const y = py - rect.top;
          card.style.setProperty("--mx", x + "px");
          card.style.setProperty("--my", y + "px");

          if (tiltEnabled && card.matches(".feature-card, .step-card, .stat-card, [data-tilt]")) {
            const rx = Math.max(-5, Math.min(5, ((y / rect.height) - 0.5) * -8));
            const ry = Math.max(-5, Math.min(5, ((x / rect.width) - 0.5) * 8));
            card.style.transform = `perspective(900px) rotateX(${rx.toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg) translateY(-4px)`;
          }
        });
      }, { passive: true });

      card.addEventListener("pointerleave", () => {
        if (rafId) { cancelAnimationFrame(rafId); rafId = null; }
        card.style.transform = "";
        card.style.willChange = "auto";
      }, { passive: true });
    });

    if (canTilt) {
      root.querySelectorAll(".button-primary, .btn-primary, .btn-magnetic").forEach((btn) => {
        if (btn.dataset.magneticBound) return;
        btn.dataset.magneticBound = "1";
        let rafId = null;
        let mx = 0;
        let my = 0;

        btn.addEventListener("pointerenter", () => { btn.style.willChange = "translate, transform"; }, { passive: true });
        btn.addEventListener("pointermove", (e) => {
          if (btn.disabled || isActivelyScrolling()) return;
          mx = e.clientX;
          my = e.clientY;
          if (rafId) return;
          rafId = requestAnimationFrame(() => {
            rafId = null;
            const r = btn.getBoundingClientRect();
            const dx = Math.max(-8, Math.min(8, ((mx - (r.left + r.width / 2)) / Math.max(1, r.width / 2)) * 8));
            const dy = Math.max(-6, Math.min(6, ((my - (r.top + r.height / 2)) / Math.max(1, r.height / 2)) * 6));
            btn.style.setProperty("--mag-x", dx.toFixed(1) + "px");
            btn.style.setProperty("--mag-y", dy.toFixed(1) + "px");
          });
        }, { passive: true });
        btn.addEventListener("pointerleave", () => {
          if (rafId) { cancelAnimationFrame(rafId); rafId = null; }
          btn.style.setProperty("--mag-x", "0px");
          btn.style.setProperty("--mag-y", "0px");
          btn.style.willChange = "auto";
        }, { passive: true });
      });
    }
  }

  function bindGlobalButtonRipples() {
    if (prefersReducedMotion()) return;
    document.addEventListener("click", (e) => {
      const btn = e.target.closest(".button, .btn, .theme-toggle-btn");
      if (!btn || btn.disabled) return;
      const r = btn.getBoundingClientRect();
      const size = Math.max(r.width, r.height) * 1.4;
      const x = (e.clientX ? e.clientX - r.left : r.width / 2) - size / 2;
      const y = (e.clientY ? e.clientY - r.top : r.height / 2) - size / 2;

      const rip = document.createElement("span");
      rip.className = "sv-ripple";
      rip.style.width = size + "px";
      rip.style.height = size + "px";
      rip.style.left = x + "px";
      rip.style.top = y + "px";
      btn.appendChild(rip);
      rip.addEventListener("animationend", () => rip.remove(), { once: true });
    });
  }

  /* ===== Unified Scroll Reveal (--i CSS stagger capped at 5, cleared after entrance) ===== */
  function initScrollReveal() {
    document.querySelectorAll(".steps-grid, .features-grid, .stats-grid").forEach((group) => {
      Array.from(group.children).forEach((child, idx) => {
        if (!child.classList.contains("reveal")) child.classList.add("reveal");
        child.style.setProperty("--i", String(Math.min(idx, 5)));
      });
    });

    const els = Array.from(document.querySelectorAll(".reveal"));
    if (!els.length) return;

    const markRevealed = (el) => {
      if (el.classList.contains("revealed")) return;
      el.classList.add("revealed");
      const staggerIdx = Math.min(Number(el.style.getPropertyValue("--i") || 0), 5);
      const settleMs = MOTION.durSlow + (staggerIdx * MOTION.stagger) + 40;
      const settle = () => el.classList.add("reveal-settled");
      // Clear stagger delay and restore 180ms hover transition right after entrance finishes
      el.addEventListener("transitionend", settle, { once: true });
      setTimeout(settle, settleMs);
    };

    if (!("IntersectionObserver" in window) || prefersReducedMotion()) {
      els.forEach((el) => {
        el.classList.add("revealed", "reveal-settled");
      });
      return;
    }

    // Ensure above-the-fold elements appear right away within initial frames
    els.forEach((el) => {
      const rect = el.getBoundingClientRect();
      if (rect.top < window.innerHeight * 0.92 && rect.bottom > 0) {
        requestAnimationFrame(() => markRevealed(el));
      }
    });

    const io = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          markRevealed(entry.target);
          io.unobserve(entry.target);
        }
      });
    }, { rootMargin: "0px 0px -8% 0px", threshold: 0.02 });

    els.forEach((el) => {
      if (!el.classList.contains("revealed")) io.observe(el);
    });
  }

  /* ===== Swipeable Progress-Bar Toasts & Focus Trap ===== */
  function enhanceToast(toast, durationMs = 4600, onDismiss) {
    toast.style.setProperty("--toast-dur", durationMs + "ms");
    const prog = document.createElement("div");
    prog.className = "toast-progress";
    toast.appendChild(prog);

    let startX = 0;
    let dx = 0;
    let dragging = false;
    const dismiss = () => {
      if (toast.dataset.leaving) return;
      toast.dataset.leaving = "1";
      toast.classList.add("toast-leaving");
      window.setTimeout(() => {
        toast.remove();
        if (onDismiss) onDismiss();
      }, 240);
    };

    toast.addEventListener("pointerdown", (e) => {
      if (e.target.closest("button")) return;
      dragging = true;
      startX = e.clientX;
      toast.style.transition = "none";
    }, { passive: true });
    toast.addEventListener("pointermove", (e) => {
      if (!dragging) return;
      dx = Math.max(-40, e.clientX - startX);
      toast.style.transform = `translateX(${dx}px)`;
      toast.style.opacity = String(Math.max(0.2, 1 - Math.abs(dx) / 180));
    }, { passive: true });
    const finishDrag = () => {
      if (!dragging) return;
      dragging = false;
      toast.style.transition = "";
      if (Math.abs(dx) > 72) dismiss();
      else { toast.style.transform = ""; toast.style.opacity = ""; }
      dx = 0;
    };
    toast.addEventListener("pointerup", finishDrag, { passive: true });
    toast.addEventListener("pointercancel", finishDrag, { passive: true });
    return dismiss;
  }

  let restoreFocusEl = null;
  function trapFocus(dialogRoot) {
    if (!dialogRoot) return () => {};
    restoreFocusEl = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    const selector = 'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';
    const focusFirst = () => {
      const nodes = Array.from(dialogRoot.querySelectorAll(selector)).filter((n) => n.offsetParent !== null);
      if (nodes.length) nodes[0].focus({ preventScroll: true });
    };
    requestAnimationFrame(focusFirst);

    const onKeyDown = (e) => {
      if (e.key !== "Tab" || dialogRoot.closest("[hidden]")) return;
      const nodes = Array.from(dialogRoot.querySelectorAll(selector)).filter((n) => n.offsetParent !== null);
      if (!nodes.length) return;
      const first = nodes[0];
      const last = nodes[nodes.length - 1];
      if (e.shiftKey && document.activeElement === first) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    };
    dialogRoot.addEventListener("keydown", onKeyDown);
    return () => {
      dialogRoot.removeEventListener("keydown", onKeyDown);
      if (restoreFocusEl && document.contains(restoreFocusEl)) {
        restoreFocusEl.focus({ preventScroll: true });
      }
      restoreFocusEl = null;
    };
  }

  /* ===== Command Palette (Ctrl/Cmd + K) ===== */
  let paletteEl = null;
  let paletteOpen = false;
  let paletteItems = [];
  let paletteActiveIdx = 0;
  let releasePaletteTrap = null;

  function getCommandItems() {
    const isWorkspace = Boolean(document.getElementById("view-upload"));
    return [
      {
        title: "Send a File (Upload & Encrypt)",
        hint: "Transfer workspace",
        shortcut: "U",
        icon: "upload",
        run: () => isWorkspace && typeof openView === "function" ? openView("upload") : (window.location.href = "/upload.html#upload")
      },
      {
        title: "My Transfers & Vault",
        hint: "Encrypted files",
        shortcut: "M",
        icon: "folder",
        run: () => isWorkspace && typeof openView === "function" ? openView("my-files") : (window.location.href = "/upload.html#my-files")
      },
      {
        title: "Shared Links & Grants",
        hint: "Active links & permissions",
        shortcut: "S",
        icon: "share",
        run: () => isWorkspace && typeof openView === "function" ? openView("shared-by-me") : (window.location.href = "/upload.html#shared-by-me")
      },
      {
        title: "Dashboard Overview",
        hint: "Telemetry & recent files",
        shortcut: "D",
        icon: "grid",
        run: () => isWorkspace && typeof openView === "function" ? openView("dashboard") : (window.location.href = "/upload.html#dashboard")
      },
      {
        title: "Storage Analytics",
        hint: "Categories & trends",
        shortcut: "A",
        icon: "chart",
        run: () => isWorkspace && typeof openView === "function" ? openView("analytics") : (window.location.href = "/upload.html#analytics")
      },
      {
        title: "Security Center & 2FA",
        hint: "Keys, logs & authenticator",
        shortcut: "2",
        icon: "lock",
        run: () => isWorkspace && typeof openView === "function" ? openView("security") : (window.location.href = "/upload.html#security")
      },
      {
        title: "Friends & Collaborators",
        hint: "Trusted contacts",
        shortcut: "F",
        icon: "users",
        run: () => { window.location.href = "/friends.html"; }
      },
      {
        title: `Toggle Theme (Switch to ${getCurrentTheme() === "light" ? "Dark" : "Light"})`,
        hint: "Appearance",
        shortcut: "T",
        icon: "zap",
        run: () => toggleTheme(document.querySelector(".theme-toggle-btn"))
      }
    ];
  }

  function renderPaletteList(query = "") {
    if (!paletteEl) return;
    const list = paletteEl.querySelector(".cmd-list");
    const q = query.trim().toLowerCase();
    paletteItems = getCommandItems().filter((item) =>
      !q || item.title.toLowerCase().includes(q) || item.hint.toLowerCase().includes(q)
    );
    paletteActiveIdx = Math.min(paletteActiveIdx, Math.max(0, paletteItems.length - 1));
    if (!paletteItems.length) {
      list.innerHTML = `<div class="cmd-empty">No matching actions found.</div>`;
      return;
    }
    list.innerHTML = paletteItems.map((item, idx) => `
      <button type="button" class="cmd-item row-hover ${idx === paletteActiveIdx ? "active" : ""}" data-cmd-idx="${idx}" role="option" aria-selected="${idx === paletteActiveIdx}">
        ${icon(item.icon)}
        <span class="cmd-item-body">
          <strong>${item.title}</strong>
          <small>${item.hint}</small>
        </span>
        <kbd class="cmd-kbd">${item.shortcut}</kbd>
      </button>
    `).join("");
  }

  function ensureCommandPalette() {
    if (paletteEl) return paletteEl;
    paletteEl = document.createElement("div");
    paletteEl.id = "svCmdPalette";
    paletteEl.className = "cmd-backdrop";
    paletteEl.setAttribute("role", "dialog");
    paletteEl.setAttribute("aria-modal", "true");
    paletteEl.setAttribute("aria-label", "Command Palette");
    paletteEl.hidden = true;
    paletteEl.innerHTML = `
      <div class="cmd-dialog">
        <div class="cmd-search-row">
          ${icon("search")}
          <input id="svCmdInput" type="text" class="cmd-input" placeholder="Search actions: Send a File, My Transfers, Toggle theme..." autocomplete="off">
          <kbd class="cmd-kbd">ESC</kbd>
        </div>
        <div class="cmd-list" role="listbox" aria-label="Quick Actions"></div>
      </div>
    `;
    document.body.appendChild(paletteEl);

    const input = paletteEl.querySelector("#svCmdInput");
    input.addEventListener("input", () => {
      paletteActiveIdx = 0;
      renderPaletteList(input.value);
    });

    paletteEl.addEventListener("click", (e) => {
      if (e.target === paletteEl) closeCommandPalette();
      const itemBtn = e.target.closest("[data-cmd-idx]");
      if (itemBtn) {
        const item = paletteItems[Number(itemBtn.dataset.cmdIdx)];
        closeCommandPalette();
        if (item) item.run();
      }
    });

    paletteEl.addEventListener("keydown", (e) => {
      if (e.key === "Escape") {
        e.preventDefault();
        closeCommandPalette();
      } else if (e.key === "ArrowDown" && paletteItems.length) {
        e.preventDefault();
        paletteActiveIdx = (paletteActiveIdx + 1) % paletteItems.length;
        renderPaletteList(input.value);
      } else if (e.key === "ArrowUp" && paletteItems.length) {
        e.preventDefault();
        paletteActiveIdx = (paletteActiveIdx - 1 + paletteItems.length) % paletteItems.length;
        renderPaletteList(input.value);
      } else if (e.key === "Enter" && paletteItems[paletteActiveIdx]) {
        e.preventDefault();
        const item = paletteItems[paletteActiveIdx];
        closeCommandPalette();
        item.run();
      }
    });
    return paletteEl;
  }

  function openCommandPalette() {
    const el = ensureCommandPalette();
    paletteActiveIdx = 0;
    const inp = el.querySelector("#svCmdInput");
    inp.value = "";
    renderPaletteList("");
    el.hidden = false;
    paletteOpen = true;
    document.body.classList.add("modal-open");
    releasePaletteTrap = trapFocus(el.querySelector(".cmd-dialog"));
    requestAnimationFrame(() => inp.focus());
  }

  function closeCommandPalette() {
    if (!paletteEl || !paletteOpen) return;
    paletteEl.hidden = true;
    paletteOpen = false;
    document.body.classList.remove("modal-open");
    if (releasePaletteTrap) { releasePaletteTrap(); releasePaletteTrap = null; }
  }

  function initCommandPaletteShortcut() {
    document.addEventListener("keydown", (e) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
        e.preventDefault();
        if (paletteOpen) closeCommandPalette();
        else openCommandPalette();
      }
    });
    document.querySelectorAll("[data-cmd-open]").forEach((btn) => {
      if (btn.dataset.cmdBound) return;
      btn.dataset.cmdBound = "1";
      btn.addEventListener("click", openCommandPalette);
    });
  }

  /* ===== Theme Engine & View Transitions (350ms --dur-theme) ===== */
  const META_COLORS = { dark: "#0A0B12", light: "#F6F5FB" };

  function getStoredTheme() {
    try {
      const val = window.localStorage.getItem("theme");
      return (val === "light" || val === "dark") ? val : null;
    } catch (_) {
      return null;
    }
  }

  function saveStoredTheme(theme) {
    try { window.localStorage.setItem("theme", theme); } catch (_) {}
  }

  function getSystemTheme() {
    return window.matchMedia && window.matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark";
  }

  function getCurrentTheme() {
    const attr = document.documentElement.getAttribute("data-theme");
    if (attr === "light" || attr === "dark") return attr;
    return getStoredTheme() || getSystemTheme();
  }

  function syncThemeControls(theme) {
    const isLight = theme === "light";
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute("content", META_COLORS[theme] || META_COLORS.dark);

    document.querySelectorAll(".theme-toggle-btn").forEach((btn) => {
      btn.setAttribute("aria-label", isLight ? "Switch to dark theme" : "Switch to light theme");
      btn.setAttribute("aria-pressed", String(isLight));
      btn.setAttribute("data-tooltip", isLight ? "Light mode" : "Dark mode");
    });
  }

  function applyTheme(theme) {
    document.documentElement.setAttribute("data-theme", theme);
    syncThemeControls(theme);
  }

  let toggleSeq = 0;
  function buildThemeToggleButton() {
    toggleSeq += 1;
    const maskId = `svMoonMask-${toggleSeq}`;
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "theme-toggle-btn";
    btn.innerHTML = `
      <span class="theme-icons" aria-hidden="true">
        <svg class="icon-moon" viewBox="0 0 24 24" fill="currentColor">
          <defs>
            <mask id="${maskId}">
              <rect x="0" y="0" width="24" height="24" fill="white"/>
              <circle class="moon-cut" cx="17" cy="7" r="6" fill="black"/>
            </mask>
          </defs>
          <circle cx="12" cy="12" r="8" mask="url(#${maskId})"/>
        </svg>
        <svg class="icon-sun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="12" cy="12" r="4"/>
          <g class="sun-rays">
            <line x1="12" y1="2" x2="12" y2="4"/>
            <line x1="12" y1="20" x2="12" y2="22"/>
            <line x1="4.93" y1="4.93" x2="6.34" y2="6.34"/>
            <line x1="17.66" y1="17.66" x2="19.07" y2="19.07"/>
            <line x1="2" y1="12" x2="4" y2="12"/>
            <line x1="20" y1="12" x2="22" y2="12"/>
            <line x1="6.34" y1="17.66" x2="4.93" y2="19.07"/>
            <line x1="19.07" y1="4.93" x2="17.66" y2="6.34"/>
          </g>
        </svg>
      </span>
    `;
    btn.addEventListener("click", (event) => toggleTheme(btn, event));
    return btn;
  }

  function mountThemeToggles(root = document) {
    root.querySelectorAll("[data-theme-toggle-slot]").forEach((slot) => {
      if (slot.dataset.mounted === "1") return;
      slot.dataset.mounted = "1";
      slot.replaceChildren(buildThemeToggleButton());
    });
    syncThemeControls(getCurrentTheme());
  }

  function toggleTheme(sourceBtn, event) {
    const nextTheme = getCurrentTheme() === "light" ? "dark" : "light";
    saveStoredTheme(nextTheme);

    if (prefersReducedMotion()) {
      applyTheme(nextTheme);
      return;
    }

    if (typeof document.startViewTransition === "function") {
      const rect = sourceBtn ? sourceBtn.getBoundingClientRect() : null;
      const cx = (event && event.clientX) ? event.clientX : (rect ? rect.left + rect.width / 2 : window.innerWidth / 2);
      const cy = (event && event.clientY) ? event.clientY : (rect ? rect.top + rect.height / 2 : window.innerHeight / 2);
      const maxRadius = Math.hypot(
        Math.max(cx, window.innerWidth - cx),
        Math.max(cy, window.innerHeight - cy)
      );

      const transition = document.startViewTransition(() => {
        applyTheme(nextTheme);
      });

      transition.ready.then(() => {
        document.documentElement.animate(
          {
            clipPath: [
              `circle(0px at ${cx}px ${cy}px)`,
              `circle(${maxRadius}px at ${cx}px ${cy}px)`
            ]
          },
          {
            duration: 350,
            easing: "cubic-bezier(0.22, 1, 0.36, 1)",
            pseudoElement: "::view-transition-new(root)"
          }
        );
      }).catch(() => {});
      return;
    }

    document.documentElement.classList.add("theme-transitioning");
    applyTheme(nextTheme);
    window.setTimeout(() => {
      document.documentElement.classList.remove("theme-transitioning");
    }, 360);
  }

  function bindSystemThemeWatcher() {
    if (!window.matchMedia) return;
    const mq = window.matchMedia("(prefers-color-scheme: light)");
    const handler = (e) => {
      if (getStoredTheme()) return;
      applyTheme(e.matches ? "light" : "dark");
    };
    if (typeof mq.addEventListener === "function") mq.addEventListener("change", handler);
    else if (typeof mq.addListener === "function") mq.addListener(handler);
  }

  /* ===== Accessible Custom Glass Selects (preserves native <select> DOM API) ===== */
  let openSelectState = null;

  function closeOpenSelect(restoreFocus = false) {
    if (!openSelectState) return;
    const { menu, trigger, cleanup } = openSelectState;
    openSelectState = null;
    trigger.setAttribute("aria-expanded", "false");
    menu.remove();
    cleanup();
    if (restoreFocus) trigger.focus({ preventScroll: true });
  }

  function initCustomSelects(root = document) {
    if (!root || typeof root.querySelectorAll !== "function") return;
    const nativeValueDesc = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value");

    root.querySelectorAll("select.sv-select").forEach((sel) => {
      if (sel.dataset.svCustomSelect === "1") {
        if (sel._svSyncSelect) sel._svSyncSelect();
        return;
      }
      sel.dataset.svCustomSelect = "1";

      const wrap = document.createElement("div");
      wrap.className = "sv-select-wrap";
      if (sel.style.flex) wrap.style.flex = sel.style.flex;
      if (sel.style.width === "auto") {
        wrap.style.width = "auto";
        wrap.style.minWidth = "168px";
      } else if (sel.style.width) {
        wrap.style.width = sel.style.width;
      }

      const trigger = document.createElement("button");
      trigger.type = "button";
      trigger.className = "sv-select-trigger";
      trigger.setAttribute("aria-haspopup", "listbox");
      trigger.setAttribute("aria-expanded", "false");
      if (sel.style.minHeight) trigger.style.minHeight = sel.style.minHeight;
      const ariaLbl = sel.getAttribute("aria-label");
      if (ariaLbl) trigger.setAttribute("aria-label", ariaLbl);
      const lbl = sel.id ? document.querySelector(`label[for="${sel.id}"]`) : null;
      if (lbl) trigger.setAttribute("aria-labelledby", lbl.id || (lbl.id = "lbl-" + sel.id));

      const valSpan = document.createElement("span");
      valSpan.className = "sv-select-value";
      const chevSpan = document.createElement("span");
      chevSpan.className = "sv-select-chevron";
      chevSpan.setAttribute("aria-hidden", "true");
      chevSpan.innerHTML = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><polyline points="6 9 12 15 18 9"/></svg>';
      trigger.append(valSpan, chevSpan);

      sel.parentNode.insertBefore(wrap, sel);
      wrap.append(sel, trigger);
      sel.classList.add("sv-select-native");
      sel.tabIndex = -1;
      sel.setAttribute("aria-hidden", "true");

      const syncTrigger = () => {
        const opt = sel.options[sel.selectedIndex] || sel.options[0];
        const text = opt ? opt.textContent : "Select...";
        valSpan.textContent = text;
        valSpan.classList.toggle("is-placeholder", !sel.value && /^(--|Select|Upload a file)/i.test(text.trim()));
        trigger.disabled = sel.disabled;
      };
      sel._svSyncSelect = syncTrigger;

      if (nativeValueDesc && nativeValueDesc.configurable) {
        Object.defineProperty(sel, "value", {
          configurable: true,
          get() { return nativeValueDesc.get.call(this); },
          set(v) {
            nativeValueDesc.set.call(this, v);
            syncTrigger();
          }
        });
      }

      sel.addEventListener("change", syncTrigger);
      sel.addEventListener("focus", () => trigger.focus({ preventScroll: true }));

      const mo = new MutationObserver(syncTrigger);
      mo.observe(sel, { childList: true, subtree: true, characterData: true, attributes: true });

      const openMenu = () => {
        if (openSelectState && openSelectState.sel === sel) {
          closeOpenSelect(true);
          return;
        }
        closeOpenSelect(false);
        const options = Array.from(sel.options);
        if (!options.length) return;

        const menu = document.createElement("div");
        menu.className = "sv-select-menu";
        menu.setAttribute("role", "listbox");
        if (trigger.getAttribute("aria-label")) menu.setAttribute("aria-label", trigger.getAttribute("aria-label"));

        let highlightedIdx = Math.max(0, sel.selectedIndex);
        const optionEls = options.map((opt, idx) => {
          const item = document.createElement("button");
          item.type = "button";
          item.className = "sv-select-option";
          item.setAttribute("role", "option");
          item.disabled = opt.disabled;
          const selected = idx === sel.selectedIndex;
          item.setAttribute("aria-selected", selected ? "true" : "false");
          if (idx === highlightedIdx) item.classList.add("is-highlighted");

          const labelSpan = document.createElement("span");
          labelSpan.textContent = opt.textContent;
          const checkSpan = document.createElement("span");
          checkSpan.className = "sv-select-check";
          checkSpan.setAttribute("aria-hidden", "true");
          checkSpan.innerHTML = ICONS.check;
          item.append(labelSpan, checkSpan);

          item.addEventListener("click", (ev) => {
            ev.stopPropagation();
            if (opt.disabled) return;
            sel.selectedIndex = idx;
            syncTrigger();
            sel.dispatchEvent(new Event("change", { bubbles: true }));
            closeOpenSelect(true);
          });
          item.addEventListener("pointerenter", () => {
            highlightedIdx = idx;
            optionEls.forEach((o, i) => o.classList.toggle("is-highlighted", i === idx));
          }, { passive: true });
          menu.appendChild(item);
          return item;
        });

        let backdropEl = null;
        const isSheet = window.innerWidth <= 640;
        if (isSheet) {
          backdropEl = document.createElement("div");
          backdropEl.className = "sv-select-backdrop";
          backdropEl.addEventListener("click", () => closeOpenSelect(true));
          document.body.appendChild(backdropEl);
          menu.classList.add("sv-select-sheet");
        }

        document.body.appendChild(menu);
        if (!isSheet) {
          const rect = trigger.getBoundingClientRect();
          const estHeight = Math.min(256, options.length * 38 + 14);
          const spaceBelow = window.innerHeight - rect.bottom - 10;
          const openUp = spaceBelow < estHeight && rect.top > spaceBelow;
          menu.style.left = Math.max(8, Math.min(window.innerWidth - rect.width - 8, rect.left)) + "px";
          menu.style.width = Math.max(rect.width, 160) + "px";
          if (openUp) {
            menu.style.bottom = (window.innerHeight - rect.top + 6) + "px";
          } else {
            menu.style.top = (rect.bottom + 6) + "px";
          }
        }

        trigger.setAttribute("aria-expanded", "true");
        optionEls[highlightedIdx]?.scrollIntoView({ block: "nearest" });

        const onOutside = (e) => {
          if (!menu.contains(e.target) && !trigger.contains(e.target)) closeOpenSelect(false);
        };
        const onKey = (e) => {
          if (e.key === "Escape") { e.preventDefault(); closeOpenSelect(true); return; }
          if (e.key === "ArrowDown") {
            e.preventDefault();
            highlightedIdx = (highlightedIdx + 1) % optionEls.length;
            optionEls.forEach((o, i) => o.classList.toggle("is-highlighted", i === highlightedIdx));
            optionEls[highlightedIdx]?.scrollIntoView({ block: "nearest" });
          } else if (e.key === "ArrowUp") {
            e.preventDefault();
            highlightedIdx = (highlightedIdx - 1 + optionEls.length) % optionEls.length;
            optionEls.forEach((o, i) => o.classList.toggle("is-highlighted", i === highlightedIdx));
            optionEls[highlightedIdx]?.scrollIntoView({ block: "nearest" });
          } else if (e.key === "Enter" || e.key === " ") {
            e.preventDefault();
            optionEls[highlightedIdx]?.click();
          } else if (e.key === "Tab") {
            closeOpenSelect(false);
          }
        };
        const onViewportChange = (ev) => {
          if (ev.target && menu.contains(ev.target)) return;
          closeOpenSelect(false);
        };

        document.addEventListener("pointerdown", onOutside, { passive: true });
        document.addEventListener("keydown", onKey);
        window.addEventListener("scroll", onViewportChange, { passive: true, capture: true });
        window.addEventListener("resize", onViewportChange, { passive: true });

        openSelectState = {
          sel,
          menu,
          trigger,
          cleanup: () => {
            if (backdropEl) backdropEl.remove();
            document.removeEventListener("pointerdown", onOutside);
            document.removeEventListener("keydown", onKey);
            window.removeEventListener("scroll", onViewportChange, { capture: true });
            window.removeEventListener("resize", onViewportChange);
          }
        };
      };

      trigger.addEventListener("click", (e) => {
        e.stopPropagation();
        openMenu();
      });
      trigger.addEventListener("keydown", (e) => {
        if ((e.key === "ArrowDown" || e.key === "ArrowUp" || e.key === "Enter" || e.key === " ") &&
            !(openSelectState && openSelectState.sel === sel)) {
          e.preventDefault();
          openMenu();
        }
      });

      syncTrigger();
    });
  }

  /* ===== Mobile Off-Canvas Swipe & Bottom Navigation Bar (workspace <= 640px) ===== */
  function initDrawerSwipe() {
    const bindSwipe = (drawer, direction, closeFn) => {
      if (!drawer) return;
      let startX = 0;
      let startY = 0;
      let tracking = false;
      drawer.addEventListener("touchstart", (e) => {
        if (!drawer.classList.contains("open") || !e.touches || e.touches.length !== 1) return;
        startX = e.touches[0].clientX;
        startY = e.touches[0].clientY;
        tracking = true;
      }, { passive: true });
      drawer.addEventListener("touchend", (e) => {
        if (!tracking || !e.changedTouches || !e.changedTouches.length) return;
        tracking = false;
        const dx = e.changedTouches[0].clientX - startX;
        const dy = e.changedTouches[0].clientY - startY;
        if (Math.abs(dx) > 54 && Math.abs(dx) > Math.abs(dy) * 1.35) {
          if ((direction === "left" && dx < 0) || (direction === "right" && dx > 0)) {
            closeFn();
          }
        }
      }, { passive: true });
    };

    bindSwipe(document.getElementById("appSidebar"), "left", () => {
      if (typeof window.closeMobileSidebar === "function") {
        window.closeMobileSidebar();
      } else {
        document.getElementById("appSidebar")?.classList.remove("open");
        document.getElementById("sidebarOverlay")?.classList.remove("open");
        document.getElementById("mobileMenuBtn")?.setAttribute("aria-expanded", "false");
        document.body.classList.remove("drawer-open");
      }
    });

    bindSwipe(document.getElementById("landingDrawer"), "right", () => {
      if (typeof window.closeDrawer === "function") {
        window.closeDrawer();
      } else {
        document.getElementById("landingDrawer")?.classList.remove("open");
        document.getElementById("landingOverlay")?.classList.remove("open");
        document.getElementById("landingMenuBtn")?.setAttribute("aria-expanded", "false");
        document.body.classList.remove("drawer-open");
      }
    });
  }

  function initMobileBottomNav() {
    if (!document.body.classList.contains("workspace-page")) return;

    // Surface Quick Actions inside the mobile drawer since topbar Actions pill moves out on phones
    const sidebarBottom = document.querySelector(".sidebar-bottom");
    if (sidebarBottom && !sidebarBottom.querySelector(".sidebar-cmd-btn")) {
      const cmdBtn = document.createElement("button");
      cmdBtn.type = "button";
      cmdBtn.className = "sidebar-cmd-btn";
      cmdBtn.innerHTML = `${icon("zap")}<span>Quick Actions</span>`;
      cmdBtn.addEventListener("click", () => {
        if (typeof window.closeMobileSidebar === "function") window.closeMobileSidebar();
        else {
          document.getElementById("appSidebar")?.classList.remove("open");
          document.getElementById("sidebarOverlay")?.classList.remove("open");
          document.getElementById("mobileMenuBtn")?.setAttribute("aria-expanded", "false");
          document.body.classList.remove("drawer-open");
        }
        openCommandPalette();
      });
      sidebarBottom.prepend(cmdBtn);
    }

    if (document.getElementById("mobileBottomNav")) return;

    const nav = document.createElement("nav");
    nav.id = "mobileBottomNav";
    nav.className = "mobile-bottom-nav";
    nav.setAttribute("aria-label", "Mobile Bottom Navigation");

    const items = [
      { key: "dashboard", label: "Home", icon: "grid", href: "/upload.html#dashboard", view: "dashboard" },
      { key: "upload", label: "Send", icon: "upload", href: "/upload.html#upload", view: "upload" },
      { key: "my-files", label: "Vault", icon: "folder", href: "/upload.html#my-files", view: "my-files" },
      { key: "shared-with-me", label: "Shared", icon: "share", href: "/upload.html#shared-with-me", view: "shared-with-me" },
      { key: "more", label: "More", icon: "settings", isMore: true }
    ];

    const btns = {};
    items.forEach((it) => {
      if (it.isMore) {
        const b = document.createElement("button");
        b.type = "button";
        b.className = "mobile-bottom-item";
        b.setAttribute("aria-label", "Open more destinations menu");
        b.innerHTML = `<span class="sv-icon" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><line x1="4" y1="7" x2="20" y2="7"/><line x1="4" y1="12" x2="20" y2="12"/><line x1="4" y1="17" x2="20" y2="17"/></svg></span><span>More</span>`;
        b.addEventListener("click", () => {
          if (typeof window.openMobileSidebar === "function") window.openMobileSidebar();
          else {
            document.getElementById("appSidebar")?.classList.add("open");
            document.getElementById("sidebarOverlay")?.classList.add("open");
            document.getElementById("mobileMenuBtn")?.setAttribute("aria-expanded", "true");
            document.body.classList.add("drawer-open");
          }
        });
        btns[it.key] = b;
        nav.appendChild(b);
        return;
      }

      const a = document.createElement("a");
      a.href = it.href;
      a.className = "mobile-bottom-item";
      a.innerHTML = `${icon(it.icon)}<span>${it.label}</span>`;
      a.addEventListener("click", (e) => {
        if (typeof window.openView === "function" && window.location.pathname.endsWith("/upload.html")) {
          e.preventDefault();
          window.openView(it.view);
        }
      });
      btns[it.key] = a;
      nav.appendChild(a);
    });

    document.body.appendChild(nav);

    const syncActive = () => {
      const isUpload = window.location.pathname.endsWith("/upload.html") || window.location.pathname === "/";
      const currentHash = (window.location.hash || "#dashboard").replace(/^#/, "").split("?")[0];
      const activeKey = isUpload
        ? (btns[currentHash] ? currentHash : "more")
        : "more";
      Object.entries(btns).forEach(([k, el]) => {
        const on = k === activeKey;
        el.classList.toggle("active", on);
        if (on && el.tagName === "A") el.setAttribute("aria-current", "page");
        else el.removeAttribute("aria-current");
      });
    };

    syncActive();
    window.addEventListener("hashchange", syncActive);
    window.addEventListener("popstate", syncActive);
    document.querySelectorAll(".nav-link[data-view]").forEach((l) => {
      l.addEventListener("click", () => requestAnimationFrame(syncActive));
    });
    const moTarget = document.getElementById("pageTitle");
    if (moTarget && "MutationObserver" in window) {
      new MutationObserver(syncActive).observe(moTarget, { childList: true, characterData: true, subtree: true });
    }
  }

  document.addEventListener("DOMContentLoaded", () => {
    applyTheme(getCurrentTheme());
    mountThemeToggles(document);
    bindSystemThemeWatcher();
    initPageTransitions();
    initScrollProgressAndNavbar();
    initAmbientLifecycle();
    initInertialScroll();
    initHeadlineDecode();
    initHeroParallax();
    bindInteractiveCardsAndButtons(document);
    bindGlobalButtonRipples();
    initCustomSelects(document);
    initScrollReveal();
    initCommandPaletteShortcut();
    initDrawerSwipe();
    initMobileBottomNav();
  });

  window.SVUI = {
    icon,
    fileTypeIcon,
    animateCount,
    formatCountdownRing,
    buildCountdownRingSvg,
    buildConfettiBurstHtml,
    bindSpotlightCards: bindInteractiveCardsAndButtons,
    initCustomSelects,
    initScrollReveal,
    enhanceToast,
    trapFocus,
    feedback,
    sounds: {
      isEnabled: isSoundEnabled,
      setEnabled: setSoundEnabled,
      play: playUiTone
    },
    commandPalette: {
      open: openCommandPalette,
      close: closeCommandPalette
    },
    theme: {
      get: getCurrentTheme,
      apply: applyTheme,
      toggle: toggleTheme,
      mount: mountThemeToggles
    },
    scroll: {
      refreshBounds: () => refreshScrollBoundsFn(),
      isScrolling: isActivelyScrolling
    },
    motion: MOTION
  };
})();
