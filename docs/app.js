(() => {
  'use strict';

  const THEME_STORAGE_KEY = 'dumbkaiju_theme';
  const SCANLINE_STORAGE_KEY = 'dumbkaiju_scanlines';
  const PERMS_STORAGE_KEY = 'dumbkaiju_perms';

  const THEMES = {
    showa: {
      headerBadge: '[MONARCH-TERM v1.0]',
      statusLabel: 'CRT PHOSPHOR // ONLINE',
      displayName: 'SHOWA CRT',
      watchHeader: '[MONARCH-WF]',
      metaColor: '#000000'
    },
    heisei: {
      headerBadge: 'THREAT LEVEL // NOMINAL',
      statusLabel: 'STATUS: ACTIVE',
      displayName: 'HEISEI SHIN',
      watchHeader: '[MONARCH-WF]',
      metaColor: '#0A0A0A'
    },
    pixel8bit: {
      headerBadge: '[DMG-01 // KAIJU-OS]',
      statusLabel: 'DOT MATRIX: READY',
      displayName: '8-BIT PIXEL',
      watchHeader: '[DMG-WF]',
      metaColor: '#9BBC0F'
    }
  };

  const root = document.documentElement;
  const themeButtons = document.querySelectorAll('[data-theme-target]');
  const scanlineBtn = document.getElementById('scanline-toggle');

  const navHeaderBadge = document.getElementById('nav-header-badge');
  const heroStatusLabel = document.getElementById('hero-status-label');
  const phoneThemeBadge = document.getElementById('phone-theme-badge');
  const phoneStatusLabel = document.getElementById('phone-status-label');
  const phoneModeLabel = document.getElementById('phone-mode-label');
  const footerBadge = document.getElementById('footer-badge');
  const watchHeader = document.querySelector('.watch-header');
  const themeMeta = document.querySelector('meta[name="theme-color"]');

  function applyTheme(themeKey) {
    const key = THEMES[themeKey] ? themeKey : 'showa';
    const config = THEMES[key];

    root.setAttribute('data-theme', key);
    try {
      localStorage.setItem(THEME_STORAGE_KEY, key);
    } catch (_) {
      // Ignore storage errors in restricted browsing modes
    }

    themeButtons.forEach((btn) => {
      const isActive = btn.getAttribute('data-theme-target') === key;
      btn.classList.toggle('active', isActive);
      btn.setAttribute('aria-pressed', String(isActive));
    });

    if (navHeaderBadge) navHeaderBadge.textContent = config.headerBadge;
    if (heroStatusLabel) heroStatusLabel.textContent = config.statusLabel;
    if (phoneThemeBadge) phoneThemeBadge.textContent = config.headerBadge;
    if (phoneStatusLabel) phoneStatusLabel.textContent = config.statusLabel;
    if (phoneModeLabel) phoneModeLabel.textContent = `MODE: ${config.displayName}`;
    if (footerBadge) footerBadge.textContent = config.headerBadge;
    if (watchHeader) watchHeader.textContent = config.watchHeader;
    if (themeMeta) themeMeta.setAttribute('content', config.metaColor);
  }

  function applyScanlines(enabled) {
    const state = enabled ? 'on' : 'off';
    root.setAttribute('data-scanlines', state);
    if (scanlineBtn) {
      scanlineBtn.setAttribute('aria-pressed', String(enabled));
      scanlineBtn.textContent = enabled ? 'SCAN: ON' : 'SCAN: OFF';
    }
    try {
      localStorage.setItem(SCANLINE_STORAGE_KEY, state);
    } catch (_) {
      // Ignore storage errors
    }
  }

  // Initialize theme & scanlines from localStorage
  let savedTheme = 'showa';
  let savedScanlines = true;
  try {
    const storedTheme = localStorage.getItem(THEME_STORAGE_KEY);
    if (storedTheme && THEMES[storedTheme]) savedTheme = storedTheme;
    const storedScan = localStorage.getItem(SCANLINE_STORAGE_KEY);
    if (storedScan === 'off') savedScanlines = false;
  } catch (_) {
    // Default values already set
  }

  applyTheme(savedTheme);
  applyScanlines(savedScanlines);

  themeButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      applyTheme(btn.getAttribute('data-theme-target'));
    });
  });

  if (scanlineBtn) {
    scanlineBtn.addEventListener('click', () => {
      const currentlyOn = root.getAttribute('data-scanlines') === 'on';
      applyScanlines(!currentlyOn);
    });
  }

  // Live Clock for Phone Launcher & Watch Face Preview
  const phoneClock = document.getElementById('phone-clock');
  const phoneDate = document.getElementById('phone-date');
  const watchClock = document.getElementById('watch-clock');
  const watchDate = document.getElementById('watch-date');

  const DAYS = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'];
  const MONTHS = ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC'];

  function pad2(n) {
    return String(n).padStart(2, '0');
  }

  function updateClocks() {
    const now = new Date();
    const hh = pad2(now.getHours());
    const mm = pad2(now.getMinutes());
    const ss = pad2(now.getSeconds());
    const dayName = DAYS[now.getDay()];
    const monthName = MONTHS[now.getMonth()];
    const dayNum = pad2(now.getDate());
    const monthNum = pad2(now.getMonth() + 1);
    const year = now.getFullYear();

    if (phoneClock) phoneClock.textContent = `${hh}:${mm}:${ss}`;
    if (phoneDate) phoneDate.textContent = `${dayName} // ${year}-${monthNum}-${dayNum}`;
    if (watchClock) watchClock.textContent = `${hh}:${mm}`;
    if (watchDate) watchDate.textContent = `${dayName} ${monthName} ${now.getDate()}`;
  }

  updateClocks();
  setInterval(updateClocks, 1000);

  // Interactive Pager Mode Sync between Phone & Watch Mockup
  let pagerActive = true;
  const previewPagerBtn = document.getElementById('preview-pager-btn');
  const phonePagerBtn = document.getElementById('phone-pager-btn');
  const watchPgrText = document.getElementById('watch-pgr-text');

  function renderPagerState() {
    if (phonePagerBtn) {
      phonePagerBtn.textContent = pagerActive ? '[PAGER: ON]' : '[PAGER: OFF]';
      phonePagerBtn.classList.toggle('is-active', pagerActive);
    }
    if (watchPgrText) {
      watchPgrText.textContent = pagerActive ? 'PGR:ON 42m' : 'ACT 42m';
    }
  }

  function togglePager() {
    pagerActive = !pagerActive;
    renderPagerState();
  }

  if (previewPagerBtn) previewPagerBtn.addEventListener('click', togglePager);
  if (phonePagerBtn) phonePagerBtn.addEventListener('click', togglePager);
  renderPagerState();

  // One-click Copy Buttons for ADB & Build Commands
  function copyText(text) {
    if (navigator.clipboard && window.isSecureContext) {
      return navigator.clipboard.writeText(text);
    }
    return new Promise((resolve, reject) => {
      const textarea = document.createElement('textarea');
      textarea.value = text;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      try {
        document.execCommand('copy');
        resolve();
      } catch (err) {
        reject(err);
      } finally {
        document.body.removeChild(textarea);
      }
    });
  }

  document.querySelectorAll('.copy-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const targetId = btn.getAttribute('data-copy-target');
      const codeEl = targetId ? document.getElementById(targetId) : null;
      if (!codeEl) return;

      const text = codeEl.textContent || '';
      try {
        await copyText(text.trim());
        btn.textContent = '[COPIED ✓]';
        btn.classList.add('copied');
        setTimeout(() => {
          btn.textContent = '[COPY]';
          btn.classList.remove('copied');
        }, 1600);
      } catch (_) {
        btn.textContent = '[ERR]';
        setTimeout(() => {
          btn.textContent = '[COPY]';
        }, 1600);
      }
    });
  });

  // Persist One-Time Permissions Checklist
  const permCheckboxes = document.querySelectorAll('#permissions-checklist input[data-perm-id]');
  let savedPerms = {};
  try {
    savedPerms = JSON.parse(localStorage.getItem(PERMS_STORAGE_KEY) || '{}') || {};
  } catch (_) {
    savedPerms = {};
  }

  permCheckboxes.forEach((checkbox) => {
    const id = checkbox.getAttribute('data-perm-id');
    if (id && savedPerms[id]) {
      checkbox.checked = true;
    }
    checkbox.addEventListener('change', () => {
      if (!id) return;
      savedPerms[id] = checkbox.checked;
      try {
        localStorage.setItem(PERMS_STORAGE_KEY, JSON.stringify(savedPerms));
      } catch (_) {
        // Ignore storage errors
      }
    });
  });
})();
