/* ==========================================================================
   SecureVault Shared UI Kit & Micro-Interaction Library (ui.js)
   ========================================================================== */

(function () {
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
    zap: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>'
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

  function animateCount(el, target, formatter) {
    if (!el) return;
    const end = Number(target || 0);
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches || end === 0) {
      el.textContent = formatter ? formatter(end) : String(end);
      return;
    }
    const startVal = 0;
    const duration = 380;
    const startTs = performance.now();
    function step(now) {
      const p = Math.min(1, (now - startTs) / duration);
      const eased = 1 - Math.pow(1 - p, 3);
      const current = Math.round(startVal + (end - startVal) * eased);
      el.textContent = formatter ? formatter(current) : String(current);
      if (p < 1) requestAnimationFrame(step);
    }
    requestAnimationFrame(step);
  }

  function formatCountdownRing(expiresAtIso, createdAtIso) {
    if (!expiresAtIso) {
      return {
        label: "Never expires",
        pct: 100,
        expired: false
      };
    }
    const exp = new Date(expiresAtIso).getTime();
    const now = Date.now();
    const diff = exp - now;
    if (diff <= 0) {
      return { label: "Expired", pct: 0, expired: true };
    }
    const start = createdAtIso ? new Date(createdAtIso).getTime() : (exp - 24 * 3600 * 1000);
    const total = Math.max(60 * 1000, exp - start);
    const pct = Math.max(4, Math.min(100, (diff / total) * 100));

    const hrs = Math.floor(diff / 3600000);
    const mins = Math.floor((diff % 3600000) / 60000);
    const secs = Math.floor((diff % 60000) / 1000);
    let label = "";
    if (hrs >= 24) label = `${Math.floor(hrs / 24)}d ${hrs % 24}h left`;
    else if (hrs > 0) label = `${hrs}h ${mins}m left`;
    else label = `${mins}m ${secs}s left`;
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

  function bindSpotlightCards(root = document) {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    root.querySelectorAll(".glass-card, .stat-card, .feature-card, .pillar-card").forEach((card) => {
      if (card.dataset.spotlightBound) return;
      card.dataset.spotlightBound = "1";
      card.addEventListener("pointermove", (e) => {
        const rect = card.getBoundingClientRect();
        card.style.setProperty("--mx", (e.clientX - rect.left) + "px");
        card.style.setProperty("--my", (e.clientY - rect.top) + "px");
      });
    });
  }

  function initScrollReveal() {
    const els = document.querySelectorAll(".reveal");
    if (!els.length) return;
    if (!("IntersectionObserver" in window) || window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      els.forEach((el) => el.classList.add("revealed"));
      return;
    }
    const io = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("revealed");
          io.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12 });
    els.forEach((el) => io.observe(el));
  }

  /* ===== Theme Engine & Circular View-Transition Toggle ===== */
  const META_COLORS = {
    dark: "#0A0B12",
    light: "#F6F5FB"
  };

  function getStoredTheme() {
    try {
      const val = window.localStorage.getItem("theme");
      return (val === "light" || val === "dark") ? val : null;
    } catch (_) {
      return null;
    }
  }

  function saveStoredTheme(theme) {
    try {
      window.localStorage.setItem("theme", theme);
    } catch (_) {}
  }

  function getSystemTheme() {
    return window.matchMedia && window.matchMedia("(prefers-color-scheme: light)").matches
      ? "light"
      : "dark";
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
      const nextLabel = isLight ? "Switch to dark theme" : "Switch to light theme";
      btn.setAttribute("aria-label", nextLabel);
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

    const reduceMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (reduceMotion) {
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
            duration: 600,
            easing: "cubic-bezier(0.4, 0, 0.2, 1)",
            pseudoElement: "::view-transition-new(root)"
          }
        );
      }).catch(() => {});
      return;
    }

    // Fallback smooth 300ms color crossfade
    document.documentElement.classList.add("theme-transitioning");
    applyTheme(nextTheme);
    window.setTimeout(() => {
      document.documentElement.classList.remove("theme-transitioning");
    }, 320);
  }

  function bindSystemThemeWatcher() {
    if (!window.matchMedia) return;
    const mq = window.matchMedia("(prefers-color-scheme: light)");
    const handler = (e) => {
      if (getStoredTheme()) return; // Respect explicit user preference
      applyTheme(e.matches ? "light" : "dark");
    };
    if (typeof mq.addEventListener === "function") mq.addEventListener("change", handler);
    else if (typeof mq.addListener === "function") mq.addListener(handler);
  }

  document.addEventListener("DOMContentLoaded", () => {
    applyTheme(getCurrentTheme());
    mountThemeToggles(document);
    bindSystemThemeWatcher();
    bindSpotlightCards(document);
    initScrollReveal();
  });

  window.SVUI = {
    icon,
    fileTypeIcon,
    animateCount,
    formatCountdownRing,
    buildCountdownRingSvg,
    bindSpotlightCards,
    initScrollReveal,
    theme: {
      get: getCurrentTheme,
      apply: applyTheme,
      toggle: toggleTheme,
      mount: mountThemeToggles
    }
  };
})();
