(() => {
  'use strict';

  const THEME_STORAGE_KEY = 'dumbkaiju_theme';
  const SCANLINE_STORAGE_KEY = 'dumbkaiju_scanlines';
  const PERMS_STORAGE_KEY = 'dumbkaiju_perms';
  const GUARDIAN_STORAGE_KEY = 'dumbkaiju_guardian';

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

  // v1.2.0 Interactive 8-Guardian Vector Emblems & Tap-to-Roar Synthesis
  const GUARDIANS = [
    {
      id: 'titan-01',
      code: 'TITAN-01',
      name: 'Atomic Saurian',
      pitch: 175,
      endPitch: 52,
      svg: [
        '<circle class="kaiju-svg-ring" cx="32" cy="32" r="29" fill="none" stroke-width="1.8" />',
        '<path class="kaiju-svg-accent" d="M22 18 L12 9 L28 14 Z M18 30 L7 23 L22 25 Z M16 42 L6 38 L20 36 Z" />',
        '<path class="kaiju-svg-primary" d="M17 55 L20 30 L24 16 L34 12 L51 16 L55 23 L39 26 L51 31 L48 37 L35 35 L40 55 Z" />',
        '<rect class="kaiju-svg-cutout" x="35" y="17" width="6" height="4" />',
        '<rect class="kaiju-svg-accent" x="36.5" y="18" width="3.5" height="2" />'
      ].join('')
    },
    {
      id: 'titan-02',
      code: 'TITAN-02',
      name: 'Luminous Wing',
      pitch: 310,
      endPitch: 130,
      svg: [
        '<circle class="kaiju-svg-ring" cx="32" cy="32" r="29" fill="none" stroke-width="1.8" />',
        '<path class="kaiju-svg-primary" d="M30 28 L8 12 L10 30 L28 34 Z M34 28 L56 12 L54 30 L36 34 Z M29 35 L13 38 L18 52 L30 43 Z M35 35 L51 38 L46 52 L34 43 Z" />',
        '<rect class="kaiju-svg-accent" x="29.5" y="21" width="5" height="27" />',
        '<path class="kaiju-svg-accent-stroke" stroke-width="2" d="M30 21 L23 12 M34 21 L41 12" />',
        '<circle class="kaiju-svg-accent" cx="17" cy="23" r="3" />',
        '<circle class="kaiju-svg-accent" cx="47" cy="23" r="3" />',
        '<circle class="kaiju-svg-accent" cx="22" cy="43" r="2" />',
        '<circle class="kaiju-svg-accent" cx="42" cy="43" r="2" />'
      ].join('')
    },
    {
      id: 'titan-03',
      code: 'TITAN-03',
      name: 'Smog Entity',
      pitch: 120,
      endPitch: 38,
      svg: [
        '<circle class="kaiju-svg-ring" cx="32" cy="32" r="29" fill="none" stroke-width="1.8" />',
        '<path class="kaiju-svg-accent-stroke" stroke-width="2" d="M24 12 L24 6 M33 10 L35 5 M42 14 L45 9" />',
        '<path class="kaiju-svg-primary" d="M14 53 L12 37 L18 24 L26 15 L37 13 L47 21 L52 34 L50 53 L40 50 L32 54 L23 50 Z" />',
        '<path class="kaiju-svg-cutout" d="M20 26 L29 29 L27 34 L19 31 Z M44 26 L35 29 L37 34 L45 31 Z" />',
        '<path class="kaiju-svg-accent" d="M21 27.5 L27.5 29.5 L26 32.5 L20.5 30.5 Z M43 27.5 L36.5 29.5 L38 32.5 L43.5 30.5 Z M29 40 L35 40 L37 46 L32 49 L27 46 Z" />'
      ].join('')
    },
    {
      id: 'titan-04',
      code: 'TITAN-04',
      name: 'Mecha-Unit',
      pitch: 240,
      endPitch: 74,
      svg: [
        '<rect class="kaiju-svg-ring" x="8" y="8" width="48" height="48" fill="none" stroke-width="1.6" />',
        '<path class="kaiju-svg-primary" d="M11 53 L13 36 L21 39 L20 53 Z M53 53 L51 36 L43 39 L44 53 Z M22 53 L23 24 L29 14 L35 14 L41 24 L42 53 L36 53 L35 44 L29 44 L28 53 Z" />',
        '<path class="kaiju-svg-accent" d="M32 6 L28 16 L36 16 Z M32 37 L36 41 L32 45 L28 41 Z" />',
        '<rect class="kaiju-svg-cutout" x="24" y="25" width="16" height="6" />',
        '<rect class="kaiju-svg-accent" x="25.5" y="26.5" width="13" height="3" />'
      ].join('')
    },
    {
      id: 'titan-05',
      code: 'TITAN-05',
      name: 'Golden Hydra',
      pitch: 265,
      endPitch: 86,
      svg: [
        '<circle class="kaiju-svg-ring" cx="32" cy="32" r="29" fill="none" stroke-width="1.8" />',
        '<path class="kaiju-svg-primary" d="M28 38 L8 20 L12 40 L26 44 Z M36 38 L56 20 L52 40 L38 44 Z M29 53 L29 22 L26 14 L32 10 L38 14 L35 22 L35 53 Z M28 46 L18 28 L13 21 L19 18 L24 25 L30 42 Z M36 46 L46 28 L51 21 L45 18 L40 25 L34 42 Z" />',
        '<path class="kaiju-svg-accent" d="M32 5 L29 11 L35 11 Z M12 16 L17 18 L14 22 Z M52 16 L47 18 L50 22 Z M32 29 L35 34 L32 39 L29 34 Z" />',
        '<path class="kaiju-svg-accent-stroke" stroke-width="1.8" d="M16 11 L22 15 M48 11 L42 15" />'
      ].join('')
    },
    {
      id: 'titan-06',
      code: 'TITAN-06',
      name: 'Volcanic Wing',
      pitch: 290,
      endPitch: 96,
      svg: [
        '<circle class="kaiju-svg-ring" cx="32" cy="32" r="29" fill="none" stroke-width="1.8" />',
        '<path class="kaiju-svg-primary" d="M32 30 L7 15 L14 34 L26 36 L22 52 L32 45 L42 52 L38 36 L50 34 L57 15 Z" />',
        '<path class="kaiju-svg-accent" d="M27 22 L20 11 L33 17 L41 22 L33 27 Z M32 29 L36 35 L32 41 L28 35 Z" />',
        '<rect class="kaiju-svg-cutout" x="32" y="19" width="3" height="2.5" />'
      ].join('')
    },
    {
      id: 'titan-07',
      code: 'TITAN-07',
      name: 'Skull Titan',
      pitch: 145,
      endPitch: 44,
      svg: [
        '<circle class="kaiju-svg-ring" cx="32" cy="32" r="29" fill="none" stroke-width="1.8" />',
        '<path class="kaiju-svg-accent" d="M14 28 L8 23 L17 23 Z M13 39 L7 36 L15 35 Z" />',
        '<path class="kaiju-svg-primary" d="M15 52 L17 30 L24 16 L39 14 L51 22 L53 33 L41 35 L50 41 L46 47 L33 44 L36 53 Z" />',
        '<path class="kaiju-svg-cutout" d="M31 20 L40 22 L38 28 L30 26 Z" />',
        '<rect class="kaiju-svg-accent" x="33" y="22.5" width="4" height="3" />',
        '<path class="kaiju-svg-accent" d="M43 34 L45 38 L47 34 Z M41 44 L43 40 L45 44 Z" />'
      ].join('')
    },
    {
      id: 'titan-08',
      code: 'TITAN-08',
      name: 'Astro Crystal',
      pitch: 225,
      endPitch: 64,
      svg: [
        '<polygon class="kaiju-svg-ring" points="32,4 56,18 56,46 32,60 8,46 8,18" fill="none" stroke-width="1.6" />',
        '<path class="kaiju-svg-primary" d="M19 53 L22 30 L27 16 L32 10 L37 16 L42 30 L45 53 Z M19 36 L10 24 L14 42 Z M45 36 L54 24 L50 42 Z" />',
        '<path class="kaiju-svg-accent" d="M32 5 L28 13 L36 13 Z M11 19 L17 26 L12 28 Z M53 19 L47 26 L52 28 Z M32 30 L36 38 L32 46 L28 38 Z" />',
        '<rect class="kaiju-svg-cutout" x="25.5" y="20.5" width="4.5" height="3.5" />',
        '<rect class="kaiju-svg-cutout" x="34" y="20.5" width="4.5" height="3.5" />',
        '<rect class="kaiju-svg-accent" x="26.5" y="21.5" width="2.5" height="1.5" />',
        '<rect class="kaiju-svg-accent" x="35" y="21.5" width="2.5" height="1.5" />'
      ].join('')
    }
  ];

  const phoneFrame = document.getElementById('phone-frame');
  const emblemBtn = document.getElementById('kaiju-emblem-btn');
  const emblemSvg = document.getElementById('kaiju-emblem-svg');
  const roarStatusEl = document.getElementById('phone-roar-status');
  const guardianGrid = document.getElementById('guardian-selector-grid');
  const guardianReadout = document.getElementById('guardian-active-readout');
  const sfxBtn = document.getElementById('preview-sfx-btn');

  let activeGuardianId = 'titan-01';
  let sfxEnabled = false;
  let audioCtx = null;
  let roarTimer = null;

  try {
    const storedGuardian = localStorage.getItem(GUARDIAN_STORAGE_KEY);
    if (storedGuardian && GUARDIANS.some((g) => g.id === storedGuardian)) {
      activeGuardianId = storedGuardian;
    }
  } catch (_) {
    // Ignore storage errors
  }

  function getActiveGuardian() {
    return GUARDIANS.find((g) => g.id === activeGuardianId) || GUARDIANS[0];
  }

  function renderGuardianEmblem(guardian) {
    if (emblemSvg) {
      emblemSvg.innerHTML = `<title id="kaiju-emblem-title">${guardian.code} ${guardian.name} Emblem</title>${guardian.svg}`;
    }
    if (emblemBtn) {
      emblemBtn.setAttribute('aria-label', `Trigger ${guardian.code} ${guardian.name} roar`);
    }
    if (roarStatusEl && !roarStatusEl.classList.contains('is-roaring')) {
      roarStatusEl.textContent = `GUARDIAN: ${guardian.code} // ${guardian.name.toUpperCase()}`;
    }
    if (guardianReadout) {
      guardianReadout.textContent = `${guardian.code} // TAP EMBLEM TO ROAR`;
    }
    if (guardianGrid) {
      guardianGrid.querySelectorAll('.guardian-btn').forEach((btn) => {
        const isActive = btn.getAttribute('data-guardian-id') === guardian.id;
        btn.classList.toggle('active', isActive);
        btn.setAttribute('aria-pressed', String(isActive));
      });
    }
  }

  function selectGuardian(id) {
    const match = GUARDIANS.find((g) => g.id === id);
    if (!match) return;
    activeGuardianId = match.id;
    try {
      localStorage.setItem(GUARDIAN_STORAGE_KEY, activeGuardianId);
    } catch (_) {
      // Ignore storage errors
    }
    if (roarStatusEl) {
      roarStatusEl.classList.remove('is-roaring');
    }
    if (roarTimer) {
      clearTimeout(roarTimer);
      roarTimer = null;
    }
    renderGuardianEmblem(match);
  }

  function playSynthesizedRoar(guardian) {
    if (!sfxEnabled) return;
    const AudioContextCtor = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextCtor) return;

    try {
      if (!audioCtx) {
        audioCtx = new AudioContextCtor();
      }
      if (audioCtx.state === 'suspended') {
        audioCtx.resume();
      }

      const now = audioCtx.currentTime;
      const duration = 0.58;

      // Primary sawtooth growl sweep
      const osc = audioCtx.createOscillator();
      const lfo = audioCtx.createOscillator();
      const lfoGain = audioCtx.createGain();
      const masterGain = audioCtx.createGain();

      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(guardian.pitch * 1.15, now);
      osc.frequency.exponentialRampToValueAtTime(guardian.pitch * 0.72, now + 0.16);
      osc.frequency.exponentialRampToValueAtTime(guardian.endPitch, now + duration);

      // Modulate frequency for raspy retro kaiju texture
      lfo.type = 'square';
      lfo.frequency.setValueAtTime(28, now);
      lfoGain.gain.setValueAtTime(18, now);
      lfo.connect(lfoGain);
      lfoGain.connect(osc.frequency);

      // Filtered noise burst for breath/roar texture
      const bufferSize = Math.floor(audioCtx.sampleRate * duration);
      const noiseBuffer = audioCtx.createBuffer(1, bufferSize, audioCtx.sampleRate);
      const data = noiseBuffer.getChannelData(0);
      for (let i = 0; i < bufferSize; i += 1) {
        data[i] = Math.random() * 2 - 1;
      }
      const noise = audioCtx.createBufferSource();
      noise.buffer = noiseBuffer;

      const filter = audioCtx.createBiquadFilter();
      filter.type = 'bandpass';
      filter.frequency.setValueAtTime(920, now);
      filter.frequency.exponentialRampToValueAtTime(210, now + duration);
      filter.Q.setValueAtTime(2.4, now);

      const noiseGain = audioCtx.createGain();
      noiseGain.gain.setValueAtTime(0.001, now);
      noiseGain.gain.linearRampToValueAtTime(0.12, now + 0.04);
      noiseGain.gain.exponentialRampToValueAtTime(0.001, now + duration);

      masterGain.gain.setValueAtTime(0.001, now);
      masterGain.gain.linearRampToValueAtTime(0.16, now + 0.04);
      masterGain.gain.setValueAtTime(0.14, now + 0.24);
      masterGain.gain.exponentialRampToValueAtTime(0.001, now + duration);

      osc.connect(masterGain);
      noise.connect(filter);
      filter.connect(noiseGain);
      noiseGain.connect(masterGain);
      masterGain.connect(audioCtx.destination);

      osc.start(now);
      lfo.start(now);
      noise.start(now);
      osc.stop(now + duration);
      lfo.stop(now + duration);
      noise.stop(now + duration);
    } catch (_) {
      // Ignore Web Audio errors on restricted devices
    }
  }

  function triggerTitanRoar() {
    const guardian = getActiveGuardian();

    if (emblemBtn) {
      emblemBtn.classList.remove('is-pulsing');
      void emblemBtn.offsetWidth;
      emblemBtn.classList.add('is-pulsing');
    }

    if (phoneFrame) {
      phoneFrame.classList.remove('is-roaring');
      void phoneFrame.offsetWidth;
      phoneFrame.classList.add('is-roaring');
    }

    if (roarStatusEl) {
      roarStatusEl.textContent = '<<< TITAN ROAR DETECTED >>>';
      roarStatusEl.classList.add('is-roaring');
    }

    playSynthesizedRoar(guardian);

    if (roarTimer) clearTimeout(roarTimer);
    roarTimer = setTimeout(() => {
      if (phoneFrame) phoneFrame.classList.remove('is-roaring');
      if (emblemBtn) emblemBtn.classList.remove('is-pulsing');
      if (roarStatusEl) {
        roarStatusEl.classList.remove('is-roaring');
        const current = getActiveGuardian();
        roarStatusEl.textContent = `GUARDIAN: ${current.code} // ${current.name.toUpperCase()}`;
      }
      roarTimer = null;
    }, 1600);
  }

  if (guardianGrid) {
    GUARDIANS.forEach((guardian) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'guardian-btn';
      btn.setAttribute('data-guardian-id', guardian.id);
      btn.setAttribute('aria-pressed', String(guardian.id === activeGuardianId));
      btn.title = `${guardian.code}: ${guardian.name}`;
      btn.innerHTML = [
        `<svg class="guardian-btn-thumb" viewBox="0 0 64 64" aria-hidden="true">${guardian.svg}</svg>`,
        '<span class="guardian-btn-text">',
        `<span class="guardian-btn-code">${guardian.code}</span>`,
        `<span class="guardian-btn-name">${guardian.name}</span>`,
        '</span>'
      ].join('');
      btn.addEventListener('click', () => {
        selectGuardian(guardian.id);
      });
      guardianGrid.appendChild(btn);
    });
  }

  if (emblemBtn) {
    emblemBtn.addEventListener('click', triggerTitanRoar);
  }

  if (sfxBtn) {
    sfxBtn.addEventListener('click', () => {
      sfxEnabled = !sfxEnabled;
      sfxBtn.textContent = sfxEnabled ? 'SFX: ON' : 'SFX: OFF';
      sfxBtn.setAttribute('aria-pressed', String(sfxEnabled));
      sfxBtn.classList.toggle('is-active', sfxEnabled);
      if (sfxEnabled) {
        const AudioContextCtor = window.AudioContext || window.webkitAudioContext;
        if (AudioContextCtor && !audioCtx) {
          try {
            audioCtx = new AudioContextCtor();
          } catch (_) {
            // Ignore Web Audio initialization errors
          }
        }
      }
    });
  }

  renderGuardianEmblem(getActiveGuardian());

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
