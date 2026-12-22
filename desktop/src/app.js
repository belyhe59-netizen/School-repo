(function () {
  const DOT_DIGITS = {
    '0': ['01110', '10001', '10011', '10101', '11001', '10001', '01110'],
    '1': ['00100', '01100', '00100', '00100', '00100', '00100', '01110'],
    '2': ['01110', '10001', '00001', '00110', '01000', '10000', '11111'],
    '3': ['11110', '00001', '00001', '01110', '00001', '00001', '11110'],
    '4': ['00010', '00110', '01010', '10010', '11111', '00010', '00010'],
    '5': ['11111', '10000', '11110', '00001', '00001', '10001', '01110'],
    '6': ['01110', '10000', '10000', '11110', '10001', '10001', '01110'],
    '7': ['11111', '00001', '00010', '00100', '01000', '01000', '01000'],
    '8': ['01110', '10001', '10001', '01110', '10001', '10001', '01110'],
    '9': ['01110', '10001', '10001', '01111', '00001', '00001', '01110'],
    ':': ['00000', '00100', '00100', '00000', '00100', '00100', '00000']
  };

  const FACTS = [
    'Орбиты планет в оценках считаются по эпохе J2000',
    'Кэш сохраняется локально и открывается без интернета',
    'Нажмите Ctrl+K для быстрого поиска или ? для списка клавиш',
    'Расписание недели можно экспортировать в любой календарь (.ics)'
  ];

  const BELL_PRESETS = {
    STANDARD_830: {
      label: 'Обычный 08:30',
      bells: [
        { num: 1, start: '08:30', end: '09:15' },
        { num: 2, start: '09:25', end: '10:10' },
        { num: 3, start: '10:30', end: '11:15' },
        { num: 4, start: '11:35', end: '12:20' },
        { num: 5, start: '12:30', end: '13:15' },
        { num: 6, start: '13:25', end: '14:10' }
      ]
    },
    EARLY_800: {
      label: 'Ранний 08:00',
      bells: [
        { num: 1, start: '08:00', end: '08:45' },
        { num: 2, start: '08:55', end: '09:40' },
        { num: 3, start: '10:00', end: '10:45' },
        { num: 4, start: '11:05', end: '11:50' },
        { num: 5, start: '12:00', end: '12:45' },
        { num: 6, start: '12:55', end: '13:40' }
      ]
    },
    SHORTENED_35: {
      label: 'Сокращённый 35м',
      bells: [
        { num: 1, start: '08:30', end: '09:05' },
        { num: 2, start: '09:15', end: '09:50' },
        { num: 3, start: '10:05', end: '10:40' },
        { num: 4, start: '10:55', end: '11:30' },
        { num: 5, start: '11:40', end: '12:15' },
        { num: 6, start: '12:25', end: '13:00' }
      ]
    },
    SECOND_SHIFT_1330: {
      label: '2-я смена 13:30',
      bells: [
        { num: 1, start: '13:30', end: '14:15' },
        { num: 2, start: '14:25', end: '15:10' },
        { num: 3, start: '15:25', end: '16:10' },
        { num: 4, start: '16:25', end: '17:10' },
        { num: 5, start: '17:20', end: '18:05' },
        { num: 6, start: '18:15', end: '19:00' }
      ]
    }
  };

  const DEFAULT_BELLS = JSON.parse(JSON.stringify(BELL_PRESETS.STANDARD_830.bells));

  const DEFAULT_CFG = {
    lessonsView: 'bubbles',
    density: 'comfortable',
    gpaThreshold: 4.65,
    bellPreset: 'STANDARD_830',
    showUpcomingTests: true,
    showAttendance: true,
    showGdzHelper: true,
    gdzProvider: 'GDZ_CATALOG',
    gdzGradeOverride: 0,
    gdzAuthors: {},
    gdzBooks: {},
    gdzBookTitles: {},
    showMascot: true,
    minimizeToTray: false,
    performance: 'AUTO',
    effects: { liquidGlassEnabled: true, animationsEnabled: true, blackHoleStarsEnabled: true },
    weather: { type: 'off', count: 48, speed: 1.0, size: 1.0, brightness: 0.78 },
    network: { routeMode: 'AUTO', proxyHost: '', proxyPort: 8080, proxyIsSocks: false, bgSyncMinutes: 5 }
  };

  let cfg = JSON.parse(JSON.stringify(DEFAULT_CFG));
  let notesMap = {};
  let bells = JSON.parse(JSON.stringify(DEFAULT_BELLS));
  let sessionAuth = null;
  let loginDiary = 'mosreg';
  let storeData = { profile: {}, lessons: [], homeworks: [], marks: [], subjectMarks: [], visits: [], ranking: null, mealBalance: null, loadedRange: null, holidays: [] };
  let selectedDate = new Date();
  let selectedLessonId = null;
  let hwFilter = 'all';
  let hwSearch = '';
  let activeSettingsCat = 'appearance';
  let solarHandle = null;
  let bgTimer = null;
  let syncInFlight = false;
  let fetchedWeekKeys = new Set();
  let mascotDizzyUntil = 0;

  function escapeHtml(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function getGpaThresholds() {
    const five = Math.max(4.50, Math.min(4.90, Number(cfg.gpaThreshold) || 4.65));
    const four = Math.max(3.50, Math.min(3.90, Number((five - 1).toFixed(2))));
    return { five: Number(five.toFixed(2)), four };
  }

  function roundGradeByThreshold(avg) {
    const { five, four } = getGpaThresholds();
    if (!Number.isFinite(avg) || avg <= 0) return null;
    if (avg >= five) return 5;
    if (avg >= four) return 4;
    if (avg >= 2.50) return 3;
    return 2;
  }

  function mergeConfig(base, incoming) {
    const out = JSON.parse(JSON.stringify(base));
    if (!incoming || typeof incoming !== 'object' || Array.isArray(incoming)) return out;
    if (incoming.lessonsView === 'bubbles' || incoming.lessonsView === 'list' || incoming.lessonsView === 'cable') out.lessonsView = incoming.lessonsView;
    if (incoming.density === 'comfortable' || incoming.density === 'compact') out.density = incoming.density;
    if (Number.isFinite(Number(incoming.gpaThreshold))) {
      out.gpaThreshold = Number(Math.max(4.50, Math.min(4.90, Number(incoming.gpaThreshold))).toFixed(2));
    }
    if (typeof incoming.bellPreset === 'string' && (BELL_PRESETS[incoming.bellPreset] || incoming.bellPreset === 'CUSTOM')) {
      out.bellPreset = incoming.bellPreset;
    }
    if (typeof incoming.showUpcomingTests === 'boolean') out.showUpcomingTests = incoming.showUpcomingTests;
    if (typeof incoming.showAttendance === 'boolean') out.showAttendance = incoming.showAttendance;
    if (typeof incoming.showGdzHelper === 'boolean') out.showGdzHelper = incoming.showGdzHelper;
    if (['YANDEX_GDZ', 'GOOGLE_GDZ', 'GDZ_CATALOG'].includes(incoming.gdzProvider)) out.gdzProvider = incoming.gdzProvider;
    if (Number.isFinite(Number(incoming.gdzGradeOverride))) out.gdzGradeOverride = Math.max(0, Math.min(11, Math.round(Number(incoming.gdzGradeOverride))));
    if (incoming.gdzAuthors && typeof incoming.gdzAuthors === 'object' && !Array.isArray(incoming.gdzAuthors)) {
      const cleanAuthors = {};
      for (const [k, v] of Object.entries(incoming.gdzAuthors)) {
        const ck = String(k || '').trim().slice(0, 64);
        const cv = String(v || '').trim().slice(0, 64);
        if (ck && cv) cleanAuthors[ck] = cv;
      }
      out.gdzAuthors = cleanAuthors;
    }
    if (incoming.gdzBooks && typeof incoming.gdzBooks === 'object' && !Array.isArray(incoming.gdzBooks)) {
      const cleanBooks = {};
      const validBookRe = /^\/class-(?:1[01]|[1-9])\/[a-z0-9_-]+\/[a-z0-9_-]+\/$/i;
      for (const [k, v] of Object.entries(incoming.gdzBooks)) {
        const ck = String(k || '').trim().slice(0, 64);
        const cv = String(v || '').trim();
        if (ck && validBookRe.test(cv)) cleanBooks[ck] = cv;
      }
      out.gdzBooks = cleanBooks;
    }
    if (incoming.gdzBookTitles && typeof incoming.gdzBookTitles === 'object' && !Array.isArray(incoming.gdzBookTitles)) {
      const cleanTitles = {};
      for (const [k, v] of Object.entries(incoming.gdzBookTitles)) {
        const ck = String(k || '').trim().slice(0, 64);
        const cv = String(v || '').trim().slice(0, 96);
        if (ck && cv) cleanTitles[ck] = cv;
      }
      out.gdzBookTitles = cleanTitles;
    }
    if (typeof incoming.showMascot === 'boolean') out.showMascot = incoming.showMascot;
    if (typeof incoming.minimizeToTray === 'boolean') out.minimizeToTray = incoming.minimizeToTray;
    if (['AUTO', 'HIGH', 'ECO'].includes(incoming.performance)) out.performance = incoming.performance;
    if (incoming.effects && typeof incoming.effects === 'object') {
      if (typeof incoming.effects.liquidGlassEnabled === 'boolean') out.effects.liquidGlassEnabled = incoming.effects.liquidGlassEnabled;
      if (typeof incoming.effects.animationsEnabled === 'boolean') out.effects.animationsEnabled = incoming.effects.animationsEnabled;
      if (typeof incoming.effects.blackHoleStarsEnabled === 'boolean') out.effects.blackHoleStarsEnabled = incoming.effects.blackHoleStarsEnabled;
    }
    if (incoming.weather && typeof incoming.weather === 'object') {
      if (['off', 'snow', 'rain', 'sakura'].includes(incoming.weather.type)) out.weather.type = incoming.weather.type;
      if (Number.isFinite(Number(incoming.weather.count))) out.weather.count = Math.max(10, Math.min(120, Number(incoming.weather.count)));
      if (Number.isFinite(Number(incoming.weather.speed))) out.weather.speed = Math.max(0.3, Math.min(2.5, Number(incoming.weather.speed)));
      if (Number.isFinite(Number(incoming.weather.size))) out.weather.size = Math.max(0.4, Math.min(2.2, Number(incoming.weather.size)));
      if (Number.isFinite(Number(incoming.weather.brightness))) out.weather.brightness = Math.max(0.15, Math.min(1.0, Number(incoming.weather.brightness)));
    }
    if (incoming.network && typeof incoming.network === 'object') {
      if (['AUTO', 'VPN_COMPAT', 'CUSTOM_PROXY'].includes(incoming.network.routeMode)) out.network.routeMode = incoming.network.routeMode;
      if (typeof incoming.network.proxyHost === 'string') out.network.proxyHost = incoming.network.proxyHost.trim().slice(0, 255);
      if (Number.isFinite(Number(incoming.network.proxyPort))) out.network.proxyPort = Math.max(1, Math.min(65535, Number(incoming.network.proxyPort)));
      if (typeof incoming.network.proxyIsSocks === 'boolean') out.network.proxyIsSocks = incoming.network.proxyIsSocks;
      if (Number.isFinite(Number(incoming.network.bgSyncMinutes))) out.network.bgSyncMinutes = Math.max(2, Math.min(30, Number(incoming.network.bgSyncMinutes)));
    }
    return out;
  }

  function hasTzSuffix(iso) {
    return typeof iso === 'string' && /(Z|[+-]\d{2}:?\d{2})$/.test(iso.trim());
  }

  function formatTimeHm(iso) {
    if (!iso) return '--:--';
    if (hasTzSuffix(iso)) {
      const d = new Date(iso);
      if (!Number.isNaN(d.getTime())) {
        return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
      }
    }
    return String(iso).slice(11, 16) || '--:--';
  }

  function lessonDayKey(iso) {
    if (!iso) return '';
    if (hasTzSuffix(iso)) {
      const d = new Date(iso);
      if (!Number.isNaN(d.getTime())) return window.MySchoolAPI.isoDay(d);
    }
    return String(iso).slice(0, 10);
  }

  // Focus timer state & persisted daily stats
  let focusPresetMin = 25;
  let focusRemainingSec = 25 * 60;
  let focusRunning = false;
  let focusLinkedTitle = 'Свободная фокус-сессия';
  let focusStats = { dateKey: window.MySchoolAPI.isoDay(new Date()), sessionsToday: 0, minutesToday: 0, streakDays: 0 };

  function normalizeFocusStats(raw) {
    const todayKey = window.MySchoolAPI.isoDay(new Date());
    if (!raw || typeof raw !== 'object') return { dateKey: todayKey, sessionsToday: 0, minutesToday: 0, streakDays: 0 };
    if (raw.dateKey === todayKey) {
      return {
        dateKey: todayKey,
        sessionsToday: Math.max(0, Number(raw.sessionsToday) || 0),
        minutesToday: Math.max(0, Number(raw.minutesToday) || 0),
        streakDays: Math.max(0, Number(raw.streakDays) || 0)
      };
    }
    const yestKey = window.MySchoolAPI.isoDay(new Date(Date.now() - 86400000));
    return {
      dateKey: todayKey,
      sessionsToday: 0,
      minutesToday: 0,
      streakDays: raw.dateKey === yestKey ? Math.max(0, Number(raw.streakDays) || 0) : 0
    };
  }

  function renderFocusStats() {
    const sEl = document.getElementById('focus-stat-sessions');
    const mEl = document.getElementById('focus-stat-minutes');
    const stEl = document.getElementById('focus-stat-streak');
    if (sEl) sEl.textContent = String(focusStats.sessionsToday);
    if (mEl) mEl.textContent = `${focusStats.minutesToday} м`;
    if (stEl) stEl.textContent = `${focusStats.streakDays} дн`;
  }

  function recordCompletedFocusSession(minutes) {
    focusStats = normalizeFocusStats(focusStats);
    const nextStreak = focusStats.sessionsToday === 0 ? focusStats.streakDays + 1 : Math.max(1, focusStats.streakDays);
    focusStats = {
      dateKey: window.MySchoolAPI.isoDay(new Date()),
      sessionsToday: focusStats.sessionsToday + 1,
      minutesToday: focusStats.minutesToday + Math.max(1, Number(minutes) || 1),
      streakDays: nextStreak
    };
    window.myschool.writeStore('focus_stats', focusStats);
    renderFocusStats();
  }

  function renderDotClock(el, text, step = 6) {
    if (!el) return;
    const cols = [];
    for (const ch of text) cols.push(DOT_DIGITS[ch] || DOT_DIGITS[':']);
    const totalCols = cols.reduce((s, g) => s + g[0].length, 0) + Math.max(0, cols.length - 1);
    const rOn = step * 0.40, rOff = step * 0.18;
    const w = totalCols * step, h = 7 * step;
    let circles = '';
    let xOff = 0;
    for (const g of cols) {
      for (let r = 0; r < 7; r++) {
        for (let c = 0; c < g[r].length; c++) {
          const on = g[r][c] === '1';
          circles += `<circle cx="${(xOff + c + 0.5) * step}" cy="${(r + 0.5) * step}" r="${on ? rOn : rOff}" fill="${on ? '#fff' : 'rgba(255,255,255,0.13)'}"/>`;
        }
      }
      xOff += g[0].length + 1;
    }
    el.innerHTML = `<svg width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">${circles}</svg>`;
  }

  function parseMin(hhmm) {
    const p = String(hhmm || '').split(':');
    return p.length === 2 ? Number(p[0]) * 60 + Number(p[1]) : null;
  }

  function computeBellLabel(now) {
    const mins = now.getHours() * 60 + now.getMinutes();
    if (bells.length > 0) {
      const firstStart = parseMin(bells[0].start);
      if (firstStart != null && mins < firstStart) {
        return `До урока ${bells[0].num} — ${Math.max(1, firstStart - mins)} мин`;
      }
    }
    for (let i = 0; i < bells.length; i++) {
      const s = parseMin(bells[i].start), e = parseMin(bells[i].end);
      if (s == null || e == null) continue;
      if (mins >= s && mins < e) return `Урок ${bells[i].num} · до звонка ${Math.max(1, e - mins)} мин`;
      const next = bells[i + 1];
      if (next) {
        const ns = parseMin(next.start);
        if (ns != null && mins >= e && mins < ns) return `Перемена · до урока ${next.num} — ${Math.max(1, ns - mins)} мин`;
      }
    }
    return 'Учебные звонки на сегодня завершены';
  }

  function updateClocks() {
    const now = new Date();
    const t = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
    renderDotClock(document.getElementById('login-clock'), t, 5);
    renderDotClock(document.getElementById('loading-clock'), t, 6);
    renderDotClock(document.getElementById('home-clock'), t, 6);

    const mm = String(Math.floor(focusRemainingSec / 60)).padStart(2, '0');
    const ss = String(focusRemainingSec % 60).padStart(2, '0');
    renderDotClock(document.getElementById('focus-clock'), `${mm}:${ss}`, 8);
    const mini = document.getElementById('btn-focus-mini');
    if (mini) {
      mini.classList.toggle('hidden', !focusRunning);
      mini.textContent = `${mm}:${ss}`;
    }

    const bellEl = document.getElementById('home-bell-status');
    if (bellEl) bellEl.textContent = computeBellLabel(now);
    const presetBadge = document.getElementById('home-bell-preset-badge');
    if (presetBadge) {
      presetBadge.textContent = (BELL_PRESETS[cfg.bellPreset] && BELL_PRESETS[cfg.bellPreset].label) || 'Свои звонки';
    }
  }

  setInterval(() => {
    if (focusRunning && focusRemainingSec > 0) {
      focusRemainingSec--;
      if (focusRemainingSec === 0) {
        focusRunning = false;
        document.getElementById('focus-toggle').textContent = 'Старт';
        recordCompletedFocusSession(focusPresetMin);
        window.myschool.notify('Фокус-таймер', 'Сессия завершена');
      }
    }
    updateClocks();
  }, 1000);

  function showView(id) {
    document.querySelectorAll('.view').forEach((v) => v.classList.remove('active'));
    document.getElementById(id).classList.add('active');
  }

  function syncSolarActive() {
    if (!solarHandle) return;
    const marksActive = document.getElementById('tab-marks').classList.contains('active');
    const solarSub = document.getElementById('marks-sub-solar').classList.contains('active');
    solarHandle.setActive(marksActive && solarSub);
  }

  function switchTab(tab) {
    document.querySelectorAll('.nav-item[data-tab]').forEach((b) => b.classList.toggle('active', b.dataset.tab === tab));
    document.querySelectorAll('.tab-pane').forEach((p) => p.classList.toggle('active', p.id === `tab-${tab}`));
    if (tab === 'lessons') setTimeout(renderLessons, 30);
    if (tab === 'marks') renderMarksDynamicsChart();
    syncSolarActive();
  }

  function openModal(title, html) {
    document.getElementById('modal-title').textContent = title;
    document.getElementById('modal-body').innerHTML = html;
    document.getElementById('detail-modal').classList.remove('hidden');
  }
  document.getElementById('modal-close').onclick = () => document.getElementById('detail-modal').classList.add('hidden');
  document.getElementById('detail-modal').onclick = (e) => {
    if (e.target.id === 'detail-modal') document.getElementById('detail-modal').classList.add('hidden');
  };

  function openShortcutsModal() {
    const items = [
      ['1 – 6', 'Переключение разделов'],
      ['Ctrl + K', 'Быстрый поиск и команды'],
      ['?', 'Справка горячих клавиш'],
      ['R', 'Обновить данные'],
      ['[ / ]', 'Пред. / след. неделя в уроках'],
      ['T', 'Перейти к сегодняшнему дню'],
      ['Space', 'Старт / пауза фокус-таймера'],
      ['Esc', 'Закрыть окно или панель']
    ];
    openModal(
      'Горячие клавиши',
      `<div class="shortcuts-grid">${items.map(([k, desc]) => `
        <div class="shortcut-row">
          <span>${escapeHtml(desc)}</span>
          <span class="shortcut-keys"><kbd>${escapeHtml(k)}</kbd></span>
        </div>
      `).join('')}</div>`
    );
  }

  function isWeekendOrHoliday(date) {
    const key = window.MySchoolAPI.isoDay(date);
    const hol = (storeData.holidays || []).find((h) => h.date === key);
    if (hol) return { red: true, label: hol.title || 'Каникулы' };
    const dow = date.getDay();
    if (dow === 0 || dow === 6) return { red: true, label: 'Выходной день' };
    return { red: false, label: '' };
  }

  function computeOverallGpa() {
    const subjects = (storeData.subjectMarks || []).filter((s) => {
      const a = Number(s.avg);
      return Number.isFinite(a) && a > 0;
    });
    if (subjects.length > 0) {
      let total = 0;
      for (const s of subjects) {
        let wSum = 0, totalW = 0;
        for (const m of (s.marks || [])) {
          const v = Number(m.value);
          if (!Number.isFinite(v) || v <= 0) continue;
          const w = Math.max(1, Number(m.weight) || 1);
          wSum += v * w;
          totalW += w;
        }
        total += totalW > 0 ? wSum / totalW : Number(s.avg);
      }
      return total / subjects.length;
    }
    let wSum = 0, totalW = 0;
    for (const m of (storeData.marks || [])) {
      const v = Number(m.value);
      if (!Number.isFinite(v) || v <= 0) continue;
      const w = Math.max(1, Number(m.weight) || 1);
      wSum += v * w;
      totalW += w;
    }
    return totalW > 0 ? wSum / totalW : null;
  }

  function computeGradeRadar(subjectMarks) {
    const { five: th5, four: th4 } = getGpaThresholds();
    const items = [];
    for (const s of (subjectMarks || [])) {
      let wSum = 0, totalW = 0;
      for (const m of (s.marks || [])) {
        const v = Number(m.value);
        if (Number.isNaN(v) || v <= 0) continue;
        const w = Math.max(1, Number(m.weight) || 1);
        wSum += v * w;
        totalW += w;
      }
      const avg = totalW > 0 ? wSum / totalW : Number(s.avg || 0);
      if (!avg || Number.isNaN(avg)) continue;
      const effW = totalW > 0 ? totalW : 1;
      const effSum = totalW > 0 ? wSum : avg;
      const target = avg < th4 ? 4 : 5;
      const threshold = target === 4 ? th4 : th5;
      const needed = avg >= threshold ? 0 : Math.max(1, Math.ceil((threshold * effW - effSum) / Math.max(0.05, 5.0 - threshold)));
      let status = 'STABLE';
      if (avg < th4 - 0.05 || (avg >= th4 - 0.05 && avg <= th4 + 0.07)) status = 'AT_RISK';
      else if (avg < th5 && avg >= th5 - 0.40 && needed >= 1 && needed <= 3) status = 'STEP_TO_UPGRADE';
      const plural = (n) => (n % 100 >= 11 && n % 100 <= 14) ? 'пятёрок' : (n % 10 === 1 ? 'пятёрка' : (n % 10 >= 2 && n % 10 <= 4 ? 'пятёрки' : 'пятёрок'));
      const hint = status === 'STEP_TO_UPGRADE'
        ? `До ${target}: +${needed} ${plural(needed)}`
        : status === 'AT_RISK'
          ? `Риск · +${needed} ${plural(needed)} до ${target}`
          : (avg >= th5 ? 'Уверенная 5' : `Стабильно · +${needed} ${plural(needed)} до ${target}`);
      items.push({ subjectName: s.subjectName || 'Предмет', avg, needed, status, hint });
    }
    const order = { STEP_TO_UPGRADE: 0, AT_RISK: 1, STABLE: 2 };
    items.sort((a, b) => (order[a.status] - order[b.status]) || (a.status === 'AT_RISK' ? a.avg - b.avg : a.needed - b.needed));
    return items.slice(0, 4);
  }

  function buildAttendanceMetrics() {
    const todayKey = window.MySchoolAPI.isoDay(new Date());
    const pastLessons = (storeData.lessons || []).filter((l) => {
      const dk = lessonDayKey(l.start);
      return dk && dk <= todayKey && !l.cancelled;
    });
    const missedLessons = pastLessons.filter((l) => l.isMissed);
    const visits = Array.isArray(storeData.visits) ? storeData.visits : [];
    const warnings = visits.filter((v) => v.isWarning).length;
    const attended = Math.max(0, pastLessons.length - missedLessons.length);
    const pct = pastLessons.length > 0 ? Math.round((attended / pastLessons.length) * 100) : (visits.length > 0 ? 100 : null);
    return {
      visits,
      missedLessons,
      totalPastLessons: pastLessons.length,
      missedCount: missedLessons.length,
      warningCount: warnings,
      attendancePct: pct,
      lastVisit: visits[0] || null
    };
  }

  function classifyHwUrgency(dateStr) {
    const todayKey = window.MySchoolAPI.isoDay(new Date());
    const tomKey = window.MySchoolAPI.isoDay(new Date(Date.now() + 86400000));
    const d = String(dateStr || '').slice(0, 10);
    if (!d) return null;
    if (d < todayKey) return { label: 'Просрочено', cls: 'badge-overdue' };
    if (d === todayKey) return { label: 'Сегодня', cls: 'badge-today' };
    if (d === tomKey) return { label: 'Завтра', cls: '' };
    return null;
  }

  function formatDaysUntil(days) {
    if (days <= 0) return { label: 'Сегодня', urgent: true };
    if (days === 1) return { label: 'Завтра', urgent: true };
    return { label: `Через ${days} дн.`, urgent: days <= 2 };
  }

  function renderHome() {
    const today = new Date();
    const todayKey = window.MySchoolAPI.isoDay(today);
    document.getElementById('home-date-label').textContent = todayKey;

    const todayLessons = storeData.lessons.filter((l) => lessonDayKey(l.start) === todayKey);
    const activeHw = storeData.homeworks.filter((h) => !h.isDone);
    const overallGpa = computeOverallGpa();

    document.getElementById('kpi-lessons').textContent = String(todayLessons.length);
    document.getElementById('kpi-hw').textContent = String(activeHw.length);
    document.getElementById('kpi-avg').textContent = overallGpa != null ? overallGpa.toFixed(2) : '—';

    const tl = document.getElementById('home-timeline');
    tl.innerHTML = todayLessons.length
      ? todayLessons.map((l, i) => `
        <div class="timeline-row">
          <span class="mono muted">${String(i + 1).padStart(2, '0')}</span>
          <div class="timeline-subj">
            <strong>${escapeHtml(l.subjectName)}</strong>
            ${l.isControl ? '<span class="tag-mini tag-ctrl">КР</span>' : ''}
            ${l.isMissed ? '<span class="tag-mini tag-missed">Н</span>' : ''}
          </div>
          <span class="mono muted">${formatTimeHm(l.start)}–${formatTimeHm(l.finish)}</span>
          <span class="muted">каб. ${escapeHtml(l.room || '—')}</span>
        </div>`).join('')
      : '<div class="muted">На сегодня уроков нет</div>';

    // Upcoming Tests & Control Works Radar
    const testsCard = document.getElementById('home-tests-card');
    if (testsCard) {
      testsCard.classList.toggle('hidden', !cfg.showUpcomingTests);
      const testsEl = document.getElementById('home-tests-list');
      const tests = window.MySchoolAPI.extractUpcomingTests(storeData.lessons, storeData.homeworks, today);
      testsEl.innerHTML = tests.length
        ? tests.slice(0, 5).map((t) => {
            const du = formatDaysUntil(t.daysUntil);
            return `
              <div class="test-row">
                <div class="test-meta">
                  <strong>${escapeHtml(t.subjectName)}</strong>
                  <span class="test-sub">${escapeHtml(t.title)}</span>
                </div>
                <div class="test-right">
                  <span class="mono muted">${escapeHtml(t.date.slice(5))}</span>
                  <span class="tag-mini ${du.urgent ? 'tag-ctrl' : ''}">${escapeHtml(du.label)}</span>
                </div>
              </div>
            `;
          }).join('')
        : '<div class="muted">Ближайших контрольных и тестов не найдено</div>';
    }

    // Grade Radar
    const { five: th5 } = getGpaThresholds();
    const thBadge = document.getElementById('home-radar-threshold');
    if (thBadge) thBadge.textContent = `Порог ${th5.toFixed(2)}`;
    const radarEl = document.getElementById('home-radar-list');
    if (radarEl) {
      const radarItems = computeGradeRadar(storeData.subjectMarks);
      radarEl.innerHTML = radarItems.length
        ? radarItems.map((r) => `<div class="radar-row ${r.status === 'AT_RISK' ? 'radar-risk' : ''}"><div class="radar-meta"><strong>${escapeHtml(r.subjectName)}</strong><span class="radar-hint">${escapeHtml(r.hint)}</span></div><strong class="mono radar-avg">${r.avg.toFixed(2)}</strong></div>`).join('')
        : '<div class="muted">Нет данных для радара</div>';
    }

    // Compact Attendance / Visits card on Home
    const attCard = document.getElementById('home-attendance-card');
    if (attCard) {
      attCard.classList.toggle('hidden', !cfg.showAttendance);
      const att = buildAttendanceMetrics();
      const attBox = document.getElementById('home-attendance-summary');
      const pctText = att.attendancePct != null ? `${att.attendancePct}%` : '—';
      const lastLine = att.lastVisit
        ? `<div class="list-row"><span class="muted">Последний визит (${escapeHtml(att.lastVisit.date)})</span><strong class="mono">${escapeHtml(att.lastVisit.inTime)} – ${escapeHtml(att.lastVisit.outTime)}</strong></div>`
        : '<div class="muted">Данные проходной появятся после фиксации входа</div>';
      attBox.innerHTML = `
        <div class="visit-mini-grid">
          <div class="visit-stat-pill"><strong>${escapeHtml(pctText)}</strong><span>Посещаемость</span></div>
          <div class="visit-stat-pill"><strong>${att.visits.length}</strong><span>Визитов</span></div>
          <div class="visit-stat-pill"><strong style="${att.missedCount > 0 ? 'color:var(--red);' : ''}">${att.missedCount}</strong><span>Пропусков</span></div>
        </div>
        ${lastLine}
      `;
    }

    document.getElementById('home-hw-list').innerHTML = activeHw.slice(0, 4).map((h) => `
      <div class="list-row">
        <span style="flex-shrink:0;">${escapeHtml(h.subjectName)}</span>
        <span class="muted hw-preview-text" title="${escapeHtml(h.homework || '')}">${escapeHtml(h.homework || 'Без описания')}</span>
      </div>`).join('') || '<div class="muted">Активных заданий нет</div>';

    document.getElementById('home-marks-list').innerHTML = storeData.marks.slice(0, 5).map((m) => `
      <div class="list-row">
        <span>${escapeHtml(m.subjectName)}${Number(m.weight) > 1 ? ` <span class="muted mono">×${Number(m.weight)}</span>` : ''}</span>
        <strong class="mono" style="${Number(m.value) <= 3 ? 'color:var(--red);' : ''}">${escapeHtml(m.value)}</strong>
      </div>`).join('') || '<div class="muted">Оценок нет</div>';

    const hol = (storeData.holidays || [])[0];
    const holCard = document.getElementById('home-holiday-card');
    if (hol) {
      holCard.classList.remove('hidden');
      document.getElementById('home-holiday-text').textContent = `${hol.title} · ${hol.date}`;
    } else {
      holCard.classList.add('hidden');
    }
  }

  function renderWeekBar() {
    const container = document.getElementById('week-days');
    container.innerHTML = '';
    const dow = (selectedDate.getDay() + 6) % 7;
    const monday = new Date(selectedDate.getTime() - dow * 86400000);
    const names = ['пн', 'вт', 'ср', 'чт', 'пт', 'сб', 'вс'];
    const selKey = window.MySchoolAPI.isoDay(selectedDate);

    for (let i = 0; i < 7; i++) {
      const d = new Date(monday.getTime() + i * 86400000);
      const key = window.MySchoolAPI.isoDay(d);
      const st = isWeekendOrHoliday(d);
      const btn = document.createElement('button');
      btn.className = `day-pill ${key === selKey ? 'active' : ''} ${st.red ? 'red-day' : ''}`;
      btn.innerHTML = `<span class="day-num">${d.getDate()}</span><span class="day-name">${names[i]}</span>`;
      btn.onclick = () => { selectedDate = d; renderWeekBar(); renderLessons(); };
      container.appendChild(btn);
    }
  }

  async function ensureWeekLoaded(targetDate) {
    if (!sessionAuth || sessionAuth.demo || !window.MySchoolAPI.fetchWeekEvents) return;
    const dow = (targetDate.getDay() + 6) % 7;
    const mon = new Date(targetDate.getTime() - dow * 86400000);
    const monKey = window.MySchoolAPI.isoDay(mon);
    const range = storeData.loadedRange;
    if (range && monKey >= range.from && monKey <= range.to) return;
    if (fetchedWeekKeys.has(monKey)) return;
    fetchedWeekKeys.add(monKey);
    try {
      const res = await window.MySchoolAPI.fetchWeekEvents(sessionAuth, storeData.profile, targetDate);
      if (res && Array.isArray(res.lessons)) {
        const existingKeys = new Set(storeData.lessons.map((l) => `${l.id}::${l.start}`));
        for (const l of res.lessons) {
          const k = `${l.id}::${l.start}`;
          if (!existingKeys.has(k)) {
            storeData.lessons.push(l);
            existingKeys.add(k);
          }
        }
        renderLessons();
        renderHome();
      }
    } catch {}
  }

  function openGdzAuthorPicker(match) {
    const canonical = match.canonical;
    const curAuthor = (cfg.gdzAuthors && cfg.gdzAuthors[canonical]) || '';
    const curBookPath = (cfg.gdzBooks && cfg.gdzBooks[canonical]) || '';
    const chips = [''].concat(match.popularAuthors || []).map((a) => {
      const label = a || 'Авто';
      const active = !curBookPath && curAuthor.toLowerCase() === a.toLowerCase() ? 'active' : '';
      return `<button class="pill-btn gdz-author-opt ${active}" data-author="${escapeHtml(a)}">${escapeHtml(label)}</button>`;
    }).join('');
    openModal(
      `Учебник GDZ.ru · ${canonical}${match.grade ? ` · ${match.grade} кл.` : ''}`,
      `<p class="muted" style="margin-bottom:8px;">Выберите свой учебник с GDZ.ru — номера заданий будут открываться сразу на странице решения в браузере.</p>
       <div id="gdz-live-books-box" style="margin-bottom:10px;"><div class="muted" style="font-size:12px;">Загрузка списка учебников GDZ.ru...</div></div>
       <div class="muted" style="font-size:11px;margin-bottom:6px;">Или выберите автора:</div>
       <div style="display:flex;flex-wrap:wrap;gap:6px;margin-bottom:10px;">${chips}</div>
       <div style="display:flex;gap:6px;">
         <input id="gdz-author-custom" value="${escapeHtml(curAuthor)}" placeholder="Автор учебника вручную..." style="flex:1;" />
         <button id="gdz-author-save" class="pill-btn">Сохранить</button>
       </div>`
    );

    const refreshAfterPick = () => {
      saveCfg();
      document.getElementById('detail-modal').classList.add('hidden');
      renderHomeworks();
      const activeLesson = storeData.lessons.find((x) => x.id === selectedLessonId);
      if (activeLesson) selectLessonInspector(activeLesson);
    };

    document.querySelectorAll('#modal-body .gdz-author-opt').forEach((b) => {
      b.onclick = () => {
        const val = (b.dataset.author || '').trim();
        if (!cfg.gdzAuthors) cfg.gdzAuthors = {};
        if (!cfg.gdzBooks) cfg.gdzBooks = {};
        if (!cfg.gdzBookTitles) cfg.gdzBookTitles = {};
        delete cfg.gdzBooks[canonical];
        delete cfg.gdzBookTitles[canonical];
        if (val) cfg.gdzAuthors[canonical] = val;
        else delete cfg.gdzAuthors[canonical];
        refreshAfterPick();
      };
    });
    const saveBtn = document.getElementById('gdz-author-save');
    if (saveBtn) {
      saveBtn.onclick = () => {
        const val = (document.getElementById('gdz-author-custom').value || '').trim().slice(0, 64);
        if (!cfg.gdzAuthors) cfg.gdzAuthors = {};
        if (!cfg.gdzBooks) cfg.gdzBooks = {};
        if (!cfg.gdzBookTitles) cfg.gdzBookTitles = {};
        delete cfg.gdzBooks[canonical];
        delete cfg.gdzBookTitles[canonical];
        if (val) cfg.gdzAuthors[canonical] = val;
        else delete cfg.gdzAuthors[canonical];
        refreshAfterPick();
      };
    }

    if (match.grade && window.MySchoolAPI.fetchGdzBooks) {
      window.MySchoolAPI.fetchGdzBooks(match.grade, match.slug).then((books) => {
        const box = document.getElementById('gdz-live-books-box');
        if (!box) return;
        if (!books || books.length === 0) {
          box.innerHTML = '<div class="muted" style="font-size:12px;">Список учебников недоступен (офлайн или демо-режим). Выберите автора ниже.</div>';
          return;
        }
        const sorted = books.slice().sort((a, b) => Number(a.isSupplemental) - Number(b.isSupplemental)).slice(0, 14);
        box.innerHTML = `<div class="gdz-book-list">${sorted.map((bk) => {
          const active = curBookPath && curBookPath.toLowerCase() === bk.path.toLowerCase() ? 'active' : '';
          const tag = bk.isSupplemental ? '<span class="muted" style="font-size:10px;margin-left:6px;">пособие</span>' : '';
          return `<button class="gdz-book-item ${active}" data-path="${escapeHtml(bk.path)}" data-title="${escapeHtml(bk.title)}"><span>${escapeHtml(bk.title)}</span>${tag}</button>`;
        }).join('')}</div>`;
        box.querySelectorAll('.gdz-book-item').forEach((item) => {
          item.onclick = () => {
            if (!cfg.gdzBooks) cfg.gdzBooks = {};
            if (!cfg.gdzBookTitles) cfg.gdzBookTitles = {};
            cfg.gdzBooks[canonical] = item.dataset.path;
            cfg.gdzBookTitles[canonical] = (item.dataset.title || '').slice(0, 48);
            refreshAfterPick();
          };
        });
      }).catch(() => {});
    } else {
      const box = document.getElementById('gdz-live-books-box');
      if (box) box.innerHTML = '<div class="muted" style="font-size:12px;">Укажите класс в настройках для загрузки списка учебников GDZ.ru.</div>';
    }
  }

  function buildGdzBarElement(subjectName, hwText, showCatalogFallback) {
    if (!cfg.showGdzHelper || !window.MySchoolAPI.resolveHomeworkGdz) return null;
    const match = window.MySchoolAPI.resolveHomeworkGdz(subjectName, hwText, storeData.profile, cfg);
    if (!match) return null;
    if (match.tasks.length === 0 && !showCatalogFallback) return null;

    const row = document.createElement('div');
    row.className = 'gdz-row';
    if (match.tasks.length > 0) {
      match.tasks.slice(0, 5).forEach((task) => {
        const btn = document.createElement('button');
        btn.className = 'pill-btn btn-gdz-pill mono';
        btn.textContent = task.label;
        const bookHint = match.savedBookTitle || match.author || '';
        btn.title = `${match.canonical}${match.grade ? ` ${match.grade} класс` : ''}${bookHint ? ` (${bookHint})` : ''} — открыть на GDZ.ru`;
        btn.onclick = async () => {
          if (btn.dataset.busy === '1') return;
          btn.dataset.busy = '1';
          const prevText = btn.textContent;
          btn.textContent = 'GDZ...';
          try {
            const url = await window.MySchoolAPI.resolveDirectGdzUrl(match, task);
            await window.myschool.openExternal(url);
          } finally {
            btn.textContent = prevText;
            delete btn.dataset.busy;
          }
        };
        row.appendChild(btn);
      });
    } else {
      const catBtn = document.createElement('button');
      catBtn.className = 'pill-btn btn-gdz-pill';
      catBtn.textContent = `GDZ.ru${match.grade ? ` · ${match.grade} кл.` : ''}`;
      catBtn.onclick = () => {
        const url = match.savedBookPath ? `https://gdz.ru${match.savedBookPath}` : match.catalogUrl;
        window.myschool.openExternal(url);
      };
      row.appendChild(catBtn);
    }

    const authorBtn = document.createElement('button');
    authorBtn.className = 'pill-btn btn-gdz-author';
    const shortSaved = match.savedBookTitle
      ? (match.savedBookTitle.length > 24 ? `${match.savedBookTitle.slice(0, 24)}...` : match.savedBookTitle)
      : match.author;
    authorBtn.textContent = shortSaved ? `Учебник: ${shortSaved}` : 'Учебник';
    authorBtn.onclick = () => openGdzAuthorPicker(match);
    row.appendChild(authorBtn);
    return row;
  }

  function selectLessonInspector(l) {
    selectedLessonId = l.id;
    document.getElementById('inspector-title').textContent = l.subjectName;
    document.getElementById('inspector-time').textContent = `${formatTimeHm(l.start)}–${formatTimeHm(l.finish)}`;
    document.getElementById('inspector-meta').textContent = `Кабинет ${l.room || '—'}${l.teacher ? ' · ' + l.teacher : ''}`;

    const badges = [];
    if (l.isControl) badges.push(`<span class="badge badge-warn">${escapeHtml(l.controlLabel || 'Контрольная работа')}</span>`);
    if (l.isMissed) badges.push('<span class="badge badge-warn">Пропуск</span>');
    if (l.cancelled) badges.push('<span class="badge badge-warn">Отменён</span>');
    if (l.replaced) badges.push('<span class="badge">Замена</span>');
    document.getElementById('inspector-badges').innerHTML = badges.join('');

    const detailsEl = document.getElementById('inspector-details');
    detailsEl.innerHTML = `
      ${l.lessonTheme ? `<div><strong>Тема:</strong> ${escapeHtml(l.lessonTheme)}</div>` : ''}
      <div><strong>Оценка:</strong> <span class="mono">${escapeHtml(l.mark || '—')}</span></div>
      <div><strong>Задание:</strong> ${escapeHtml(l.hw || 'Не указано')}</div>
      <div id="inspector-gdz-slot"></div>
      <div style="margin-top:4px;"><button id="inspector-focus-btn" class="pill-btn pill-btn-sm">Фокус на этот урок</button></div>
    `;
    const gdzSlot = document.getElementById('inspector-gdz-slot');
    if (gdzSlot && l.hw) {
      const gdzRow = buildGdzBarElement(l.subjectName, l.hw, true);
      if (gdzRow) gdzSlot.appendChild(gdzRow);
    }
    const focusBtn = document.getElementById('inspector-focus-btn');
    if (focusBtn) {
      focusBtn.onclick = () => {
        focusLinkedTitle = `${l.subjectName}: ${(l.hw || l.lessonTheme || 'подготовка').slice(0, 42)}`;
        document.getElementById('focus-linked').textContent = focusLinkedTitle;
        switchTab('focus');
      };
    }

    const noteKey = `lesson:${l.id}`;
    const ta = document.getElementById('inspector-note-input');
    ta.value = notesMap[noteKey] || '';
    ta.oninput = () => {
      notesMap[noteKey] = ta.value;
      window.myschool.writeStore('notes', notesMap);
    };
  }

  function renderLessons() {
    const stage = document.getElementById('lessons-stage');
    stage.innerHTML = '';
    const key = window.MySchoolAPI.isoDay(selectedDate);
    const dayLessons = storeData.lessons.filter((l) => lessonDayKey(l.start) === key);

    if (dayLessons.length === 0) {
      const st = isWeekendOrHoliday(selectedDate);
      stage.innerHTML = `<div style="height:100%;display:flex;align-items:center;justify-content:center;flex-direction:column;gap:6px;"><div style="font-size:18px;font-weight:600;color:${st.red ? '#e55353' : '#fff'}">${escapeHtml(st.red ? st.label : 'Занятий нет')}</div><div class="muted mono">${escapeHtml(key)}</div></div>`;
      return;
    }

    const lessonTagsHtml = (l) => [
      l.isControl ? '<span class="tag-mini tag-ctrl">КР</span>' : '',
      l.isMissed ? '<span class="tag-mini tag-missed">Н</span>' : '',
      l.replaced ? '<span class="tag-mini">Замена</span>' : ''
    ].filter(Boolean).join(' ');

    if (cfg.lessonsView === 'list') {
      const wrap = document.createElement('div');
      wrap.style.cssText = 'padding:14px;display:flex;flex-direction:column;gap:8px;';
      dayLessons.forEach((l, idx) => {
        const card = document.createElement('div');
        card.className = `surface-card list-lesson-card ${l.id === selectedLessonId ? 'selected' : ''}`;
        card.innerHTML = `
          <div>
            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
              <strong>${String(idx + 1).padStart(2, '0')} · ${escapeHtml(l.subjectName)}</strong>
              ${lessonTagsHtml(l)}
            </div>
            <div class="muted">${formatTimeHm(l.start)}–${formatTimeHm(l.finish)} · каб. ${escapeHtml(l.room || '—')}</div>
          </div>
          <span class="mono" style="font-weight:600;">${escapeHtml(l.mark || '')}</span>
        `;
        card.onclick = () => { selectLessonInspector(l); renderLessons(); };
        wrap.appendChild(card);
      });
      stage.appendChild(wrap);
      return;
    }

    if (cfg.lessonsView === 'cable') {
      const wrap = document.createElement('div');
      wrap.className = 'cable-wrap';
      const spine = document.createElement('div');
      spine.className = 'cable-spine';
      wrap.appendChild(spine);
      dayLessons.forEach((l, idx) => {
        if (idx > 0) {
          const prevEnd = parseMin(formatTimeHm(dayLessons[idx - 1].finish));
          const curStart = parseMin(formatTimeHm(l.start));
          if (prevEnd != null && curStart != null && curStart - prevEnd > 0) {
            const brk = document.createElement('div');
            brk.className = 'cable-break';
            brk.textContent = `Перемена · ${curStart - prevEnd} мин`;
            wrap.appendChild(brk);
          }
        }
        const card = document.createElement('div');
        card.className = `surface-card cable-item ${l.id === selectedLessonId ? 'selected' : ''}`;
        card.innerHTML = `
          <div>
            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
              <strong>${String(idx + 1).padStart(2, '0')} · ${escapeHtml(l.subjectName)}</strong>
              ${lessonTagsHtml(l)}
            </div>
            <div class="muted">${formatTimeHm(l.start)}–${formatTimeHm(l.finish)} · каб. ${escapeHtml(l.room || '—')}</div>
          </div>
          <span class="mono" style="font-weight:600;">${escapeHtml(l.mark || '')}</span>
        `;
        card.onclick = () => { selectLessonInspector(l); renderLessons(); };
        wrap.appendChild(card);
      });
      stage.appendChild(wrap);
      return;
    }

    const rect = stage.getBoundingClientRect();
    const W = Math.max(280, stage.clientWidth || rect.width || 620);
    const H = Math.max(stage.clientHeight || rect.height || 440, dayLessons.length * 105);

    const pts = dayLessons.map((_, idx) => {
      const t = dayLessons.length === 1 ? 0.5 : idx / (dayLessons.length - 1);
      const lane = idx % 2 === 0 ? 0.30 : 0.68;
      const jitter = ((idx * 37) % 10 - 5) * 0.015;
      return {
        x: Math.max(58, Math.min(W - 58, W * (lane + jitter))),
        y: 66 + t * Math.max(120, H - 132),
        r: idx === 0 ? 54 : 46,
        ox: 0,
        oy: 0
      };
    });

    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('width', W); svg.setAttribute('height', H);
    svg.style.cssText = 'position:absolute;inset:0;pointer-events:none;';
    const paths = [];
    for (let i = 0; i < pts.length - 1; i++) {
      const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
      path.setAttribute('fill', 'none');
      path.setAttribute('stroke', 'rgba(255,255,255,0.34)');
      path.setAttribute('stroke-width', '1.6');
      path.setAttribute('stroke-dasharray', '6 5');
      svg.appendChild(path);
      paths.push(path);
    }
    const updateBezierPaths = () => {
      for (let i = 0; i < paths.length; i++) {
        const a = pts[i], b = pts[i + 1];
        const ax = a.x + a.ox, ay = a.y + a.oy;
        const bx = b.x + b.ox, by = b.y + b.oy;
        const midY = (ay + by) * 0.5;
        paths[i].setAttribute('d', `M ${ax} ${ay} C ${ax} ${midY}, ${bx} ${midY}, ${bx} ${by}`);
      }
    };
    updateBezierPaths();
    stage.appendChild(svg);

    const rubberPull = (d) => (Math.sign(d) * Math.abs(d)) / (1 + Math.abs(d) / 90);
    const bubbleEls = [];

    dayLessons.forEach((l, idx) => {
      const p = pts[idx];
      const div = document.createElement('div');
      div.className = `bubble-node ${l.id === selectedLessonId ? 'selected' : ''} ${l.isControl ? 'is-ctrl' : ''}`;
      div.style.cssText = `width:${p.r * 2}px;height:${p.r * 2}px;left:${p.x - p.r}px;top:${p.y - p.r}px;`;
      div.innerHTML = `<span class="bubble-num">${String(idx + 1).padStart(2, '0')}${l.isControl ? ' · КР' : ''}</span><span class="bubble-title">${escapeHtml(l.subjectName)}</span><span class="bubble-meta">${formatTimeHm(l.start)}</span>`;
      div.onmousedown = (e) => {
        if (e.button !== 0) return;
        e.stopPropagation();
        const startX = e.clientX, startY = e.clientY;
        let maxDist = 0;
        div.classList.add('dragging');
        const onMove = (me) => {
          const rawDx = me.clientX - startX;
          const rawDy = me.clientY - startY;
          maxDist = Math.max(maxDist, Math.hypot(rawDx, rawDy));
          p.ox = rubberPull(rawDx);
          p.oy = rubberPull(rawDy);
          div.style.left = `${p.x + p.ox - p.r}px`;
          div.style.top = `${p.y + p.oy - p.r}px`;
          updateBezierPaths();
        };
        const onUp = () => {
          window.removeEventListener('mousemove', onMove);
          window.removeEventListener('mouseup', onUp);
          div.classList.remove('dragging');
          if (maxDist < 5) {
            p.ox = 0; p.oy = 0;
            selectLessonInspector(l);
            renderLessons();
          } else {
            const startOx = p.ox, startOy = p.oy;
            const startTs = performance.now();
            const springBack = (now) => {
              const prog = Math.min(1, (now - startTs) / 240);
              const ease = 1 - Math.pow(1 - prog, 3);
              p.ox = startOx * (1 - ease);
              p.oy = startOy * (1 - ease);
              div.style.left = `${p.x + p.ox - p.r}px`;
              div.style.top = `${p.y + p.oy - p.r}px`;
              updateBezierPaths();
              if (prog < 1) requestAnimationFrame(springBack);
              else { p.ox = 0; p.oy = 0; updateBezierPaths(); }
            };
            requestAnimationFrame(springBack);
          }
        };
        window.addEventListener('mousemove', onMove);
        window.addEventListener('mouseup', onUp);
      };
      div.onclick = (e) => {
        if (e.detail === 0) {
          selectLessonInspector(l);
          renderLessons();
        }
      };
      bubbleEls.push({ el: div, pt: p });
      stage.appendChild(div);
    });

    stage.onclick = (e) => {
      if (e.target !== stage || !cfg.effects.animationsEnabled) return;
      const sr = stage.getBoundingClientRect();
      const mx = e.clientX - sr.left + stage.scrollLeft;
      const my = e.clientY - sr.top + stage.scrollTop;
      const ripple = document.createElement('div');
      ripple.className = 'glass-ripple';
      ripple.style.cssText = `left:${mx}px;top:${my}px;width:240px;height:240px;`;
      stage.appendChild(ripple);
      setTimeout(() => ripple.remove(), 600);
      bubbleEls.forEach(({ el, pt }) => {
        const dx = pt.x - mx, dy = pt.y - my;
        const dist = Math.hypot(dx, dy);
        if (dist > 1 && dist < 220) {
          const push = (1 - dist / 220) * 18;
          const nx = (dx / dist) * push;
          const ny = (dy / dist) * push;
          el.style.transform = `translate(${nx.toFixed(1)}px, ${ny.toFixed(1)}px)`;
          setTimeout(() => { el.style.transform = ''; }, 180);
        }
      });
    };
  }

  function renderHomeworks() {
    const list = document.getElementById('homeworks-list');
    list.innerHTML = '';
    const q = hwSearch.trim().toLowerCase();
    const filtered = storeData.homeworks.filter((h) => {
      if (hwFilter === 'active' && h.isDone) return false;
      if (hwFilter === 'done' && !h.isDone) return false;
      if (q && !h.subjectName.toLowerCase().includes(q) && !(h.homework || '').toLowerCase().includes(q)) return false;
      return true;
    });
    if (filtered.length === 0) {
      list.innerHTML = '<div class="muted">Заданий нет</div>';
      return;
    }
    filtered.forEach((h) => {
      const card = document.createElement('div');
      card.className = `surface-card hw-card ${h.isDone ? 'done' : ''}`;
      const urg = !h.isDone ? classifyHwUrgency(h.date) : null;
      const isTest = !h.isDone && window.MySchoolAPI.TEST_KEYWORDS_RE && window.MySchoolAPI.TEST_KEYWORDS_RE.test(h.homework || '');
      const urgHtml = urg ? `<span class="badge ${urg.cls}">${escapeHtml(urg.label)}</span>` : '';
      const testHtml = isTest ? '<span class="tag-mini tag-ctrl">КР</span>' : '';
      card.innerHTML = `
        <div class="hw-top">
          <strong>${escapeHtml(h.subjectName)}</strong>
          <div style="display:flex;gap:5px;align-items:center;">${testHtml}${urgHtml}<span class="badge">${h.isDone ? 'Готово' : 'Активно'}</span></div>
        </div>
        <div class="muted">${escapeHtml(h.homework || 'Без описания')}</div>
        <div class="hw-gdz-slot"></div>
        <div class="hw-actions">
          <span class="mono muted">${escapeHtml(h.date)}</span>
          <div style="display:flex;gap:6px;">
            <button class="pill-btn btn-hw-focus">В фокус</button>
            <button class="pill-btn btn-hw-toggle">${h.isDone ? 'Вернуть' : 'Сделано'}</button>
          </div>
        </div>
      `;
      const hwGdzSlot = card.querySelector('.hw-gdz-slot');
      if (hwGdzSlot) {
        const gdzRow = buildGdzBarElement(h.subjectName, h.homework || '', false);
        if (gdzRow) hwGdzSlot.appendChild(gdzRow);
      }
      card.querySelector('.btn-hw-focus').onclick = () => {
        focusLinkedTitle = `${h.subjectName}: ${(h.homework || '').slice(0, 40)}`;
        document.getElementById('focus-linked').textContent = focusLinkedTitle;
        switchTab('focus');
      };
      card.querySelector('.btn-hw-toggle').onclick = async () => {
        const prev = h.isDone;
        const next = !prev;
        h.isDone = next;
        renderHomeworks(); renderHome();
        const ok = await window.MySchoolAPI.toggleHomeworkDone(sessionAuth, h.id, next);
        if (!ok) {
          h.isDone = prev;
          renderHomeworks(); renderHome();
          openModal('Ошибка', '<p>Не удалось обновить статус домашнего задания.</p>');
        } else {
          await window.myschool.writeStore('cache', storeData);
        }
      };
      list.appendChild(card);
    });
  }

  function calcNeeded(marks, targetAvg, addVal, weight) {
    let sum = 0, wSum = 0;
    marks.forEach((m) => { sum += m.value * (m.weight || 1); wSum += (m.weight || 1); });
    if (wSum > 0 && sum / wSum >= targetAvg) return 0;
    if (addVal <= targetAvg) return null;
    for (let n = 1; n <= 30; n++) {
      if ((sum + n * weight * addVal) / (wSum + n * weight) >= targetAvg) return n;
    }
    return null;
  }

  function buildMiniSparklineSvg(marks) {
    const valid = (marks || []).filter((m) => Number.isFinite(Number(m.value)) && Number(m.value) > 0);
    if (valid.length < 2) return '';
    let cumSum = 0, cumW = 0;
    const vals = valid.map((m) => {
      const w = Math.max(1, Number(m.weight) || 1);
      cumSum += Number(m.value) * w;
      cumW += w;
      return cumSum / cumW;
    });
    const minV = Math.min(2.8, ...vals);
    const maxV = Math.max(5.0, ...vals);
    const span = Math.max(0.4, maxV - minV);
    const W = 64, H = 22, pad = 3;
    const pts = vals.map((v, i) => {
      const x = pad + (i / (vals.length - 1)) * (W - pad * 2);
      const y = H - pad - ((v - minV) / span) * (H - pad * 2);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    });
    const last = vals[vals.length - 1];
    const lastCoord = pts[pts.length - 1].split(',');
    const dotColor = last < getGpaThresholds().four ? '#E55353' : '#FFFFFF';
    return `<svg class="subj-spark" viewBox="0 0 ${W} ${H}" aria-hidden="true">
      <polyline fill="none" stroke="rgba(255,255,255,0.75)" stroke-width="1.4" stroke-linejoin="round" stroke-linecap="round" points="${pts.join(' ')}" />
      <circle cx="${lastCoord[0]}" cy="${lastCoord[1]}" r="2.2" fill="${dotColor}" />
    </svg>`;
  }

  function renderMarksDynamicsChart() {
    const svgBox = document.getElementById('marks-dynamics-svg');
    const metricsBox = document.getElementById('marks-dynamics-metrics');
    const tip = document.getElementById('marks-dynamics-tooltip');
    if (!svgBox || !metricsBox) return;

    const raw = (storeData.marks || [])
      .map((m) => ({
        date: String(m.date || '').slice(0, 10),
        value: Number(m.value),
        weight: Math.max(1, Number(m.weight) || 1),
        subjectName: m.subjectName || 'Предмет',
        comment: m.comment || ''
      }))
      .filter((m) => Number.isFinite(m.value) && m.value > 0)
      .sort((a, b) => a.date.localeCompare(b.date));

    const { five: th5 } = getGpaThresholds();

    if (raw.length === 0) {
      metricsBox.innerHTML = `<div class="dyn-stat"><span class="muted">Порог 5:</span><strong>${th5.toFixed(2)}</strong></div>`;
      svgBox.innerHTML = '<div class="muted" style="padding:36px 0;text-align:center;">Недостаточно оценок для построения динамики</div>';
      return;
    }

    let cSum = 0, cW = 0;
    const points = raw.map((m) => {
      cSum += m.value * m.weight;
      cW += m.weight;
      return Object.assign({}, m, { gpa: cSum / cW });
    });

    const firstGpa = points[0].gpa;
    const lastGpa = points[points.length - 1].gpa;
    const delta = lastGpa - firstGpa;
    const deltaStr = `${delta >= 0 ? '+' : ''}${delta.toFixed(2)}`;

    metricsBox.innerHTML = `
      <div class="dyn-stat"><span class="muted">Текущий:</span><strong>${lastGpa.toFixed(2)}</strong></div>
      <div class="dyn-stat"><span class="muted">Оценок:</span><strong>${points.length}</strong></div>
      <div class="dyn-stat"><span class="muted">Порог 5:</span><strong>${th5.toFixed(2)}</strong></div>
      <div class="dyn-stat"><span class="muted">Тренд:</span><strong style="${delta < 0 ? 'color:var(--red);' : ''}">${deltaStr}</strong></div>
    `;

    const wrapEl = document.getElementById('marks-dynamics-wrap');
    const W = Math.max(600, Math.round((wrapEl && wrapEl.clientWidth) || 880));
    const H = 152;
    const padL = 36, padR = 72, padT = 16, padB = 28;
    const plotW = W - padL - padR;
    const plotH = H - padT - padB;
    const minY = 2.5, maxY = 5.1;

    const toX = (i) => points.length === 1 ? padL + plotW * 0.5 : padL + (i / (points.length - 1)) * plotW;
    const toY = (v) => padT + ((maxY - Math.max(minY, Math.min(maxY, v))) / (maxY - minY)) * plotH;

    const coords = points.map((p, i) => ({ x: toX(i), y: toY(p.gpa), p }));
    const linePath = coords.map((c, i) => `${i === 0 ? 'M' : 'L'} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`).join(' ');
    const areaPath = `${linePath} L ${coords[coords.length - 1].x.toFixed(1)} ${(padT + plotH).toFixed(1)} L ${coords[0].x.toFixed(1)} ${(padT + plotH).toFixed(1)} Z`;

    const gridLevels = [3.0, 4.0, 5.0];
    const gridSvg = gridLevels.map((lv) => {
      const y = toY(lv).toFixed(1);
      return `<line x1="${padL}" y1="${y}" x2="${W - padR}" y2="${y}" stroke="rgba(255,255,255,0.08)" stroke-width="1"/>
              <text x="${padL - 8}" y="${Number(y) + 3}" text-anchor="end" fill="#737373" font-family="ui-monospace, monospace" font-size="10">${lv.toFixed(1)}</text>`;
    }).join('');

    const thY = toY(th5).toFixed(1);
    const thresholdSvg = `
      <line x1="${padL}" y1="${thY}" x2="${W - padR}" y2="${thY}" stroke="rgba(255,255,255,0.34)" stroke-width="1" stroke-dasharray="4 4"/>
      <rect x="${W - padR + 8}" y="${Number(thY) - 9}" width="56" height="18" rx="4" fill="#141414" stroke="rgba(255,255,255,0.25)"/>
      <text x="${W - padR + 36}" y="${Number(thY) + 3}" text-anchor="middle" fill="#ffffff" font-family="ui-monospace, monospace" font-size="10">${th5.toFixed(2)}</text>
    `;

    // Date ticks (first, middle, last) cleanly inside chart bottom margin
    const tickIdxs = points.length <= 2 ? points.map((_, i) => i) : [0, Math.floor((points.length - 1) / 2), points.length - 1];
    const dateLabelsSvg = Array.from(new Set(tickIdxs)).map((idx) => {
      const c = coords[idx];
      return `<text x="${c.x.toFixed(1)}" y="${H - 8}" text-anchor="middle" fill="#737373" font-family="ui-monospace, monospace" font-size="10">${escapeHtml(c.p.date.slice(5))}</text>`;
    }).join('');

    const dotsSvg = coords.map((c, idx) => {
      const isLow = c.p.value <= 3;
      return `<circle class="dyn-pt" data-idx="${idx}" cx="${c.x.toFixed(1)}" cy="${c.y.toFixed(1)}" r="${isLow ? 4.4 : 3.8}" fill="${isLow ? '#E55353' : '#FFFFFF'}" stroke="#000000" stroke-width="1.6" style="cursor:pointer;"/>`;
    }).join('');

    svgBox.innerHTML = `
      <svg class="dynamics-svg" viewBox="0 0 ${W} ${H}">
        <defs>
          <linearGradient id="dynAreaGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#FFFFFF" stop-opacity="0.16"/>
            <stop offset="100%" stop-color="#FFFFFF" stop-opacity="0.00"/>
          </linearGradient>
        </defs>
        ${gridSvg}
        ${thresholdSvg}
        <path d="${areaPath}" fill="url(#dynAreaGrad)"/>
        <path d="${linePath}" fill="none" stroke="#FFFFFF" stroke-width="1.9" stroke-linejoin="round" stroke-linecap="round"/>
        ${dateLabelsSvg}
        ${dotsSvg}
      </svg>
    `;

    if (tip) {
      const wrap = document.getElementById('marks-dynamics-wrap');
      svgBox.querySelectorAll('.dyn-pt').forEach((ptEl) => {
        ptEl.onmouseenter = (e) => {
          const item = points[Number(ptEl.dataset.idx)];
          if (!item) return;
          const wr = wrap.getBoundingClientRect();
          const pr = ptEl.getBoundingClientRect();
          tip.textContent = `${item.date} · ${item.subjectName}: ${item.value}${item.weight > 1 ? '×' + item.weight : ''} -> ${item.gpa.toFixed(2)}`;
          tip.classList.remove('hidden');
          const left = Math.max(8, Math.min(wr.width - 250, pr.left - wr.left - 40));
          const top = Math.max(4, pr.top - wr.top - 30);
          tip.style.left = `${left}px`;
          tip.style.top = `${top}px`;
        };
        ptEl.onmouseleave = () => tip.classList.add('hidden');
      });
    }
  }

  function renderFinalsSubtab() {
    const sumBox = document.getElementById('marks-finals-summary');
    const tblBox = document.getElementById('marks-finals-table');
    if (!sumBox || !tblBox) return;

    const subjects = storeData.subjectMarks || [];
    const overallGpa = computeOverallGpa();
    const { five: th5 } = getGpaThresholds();
    const excellentCount = subjects.filter((s) => Number(s.avg) >= th5).length;
    const rankStr = storeData.ranking && storeData.ranking.place
      ? `#${storeData.ranking.place}${storeData.ranking.total ? ' / ' + storeData.ranking.total : ''}`
      : '—';

    sumBox.innerHTML = `
      <div class="surface-card finals-kpi"><strong>${overallGpa != null ? overallGpa.toFixed(2) : '—'}</strong><span>Общий средний балл</span></div>
      <div class="surface-card finals-kpi"><strong>${excellentCount} / ${subjects.length}</strong><span>На «5» (порог ${th5.toFixed(2)})</span></div>
      <div class="surface-card finals-kpi"><strong>${escapeHtml(rankStr)}</strong><span>Рейтинг в классе</span></div>
      <div class="surface-card finals-kpi"><strong>${th5.toFixed(2)}</strong><span>Порог округления</span></div>
    `;

    if (subjects.length === 0) {
      tblBox.innerHTML = '<div class="muted" style="padding:18px;">Нет данных по учебным периодам</div>';
      return;
    }

    // Collect distinct period titles
    const periodTitles = [];
    for (const s of subjects) {
      for (const p of (s.periods || [])) {
        if (p.title && !periodTitles.includes(p.title)) periodTitles.push(p.title);
      }
    }
    const cols = periodTitles.slice(0, 4);

    const rowsHtml = subjects.map((s) => {
      const periods = s.periods || [];
      const cells = cols.map((title) => {
        const p = periods.find((x) => x.title === title);
        if (!p) return '<td class="finals-num muted">—</td>';
        const valStr = p.avg > 0 ? p.avg.toFixed(2) : '—';
        const fixStr = p.fixedValue ? ` <span class="muted">(${escapeHtml(p.fixedValue)})</span>` : '';
        return `<td class="finals-num">${escapeHtml(valStr)}${fixStr}</td>`;
      }).join('');

      let deltaHtml = '<span class="muted">—</span>';
      if (periods.length >= 2) {
        const prev = periods[periods.length - 2];
        const cur = periods[periods.length - 1];
        if (prev && cur && prev.avg > 0 && cur.avg > 0) {
          const d = cur.avg - prev.avg;
          const cls = d < 0 ? 'down' : 'up';
          deltaHtml = `<span class="period-delta ${cls}">${d >= 0 ? '+' : ''}${d.toFixed(2)}</span>`;
        }
      }

      const projected = s.yearMark || String(roundGradeByThreshold(Number(s.avg)) || '—');
      const isLow = Number(projected) > 0 && Number(projected) <= 3;

      return `
        <tr>
          <td><strong>${escapeHtml(s.subjectName)}</strong></td>
          ${cells}
          <td class="finals-num">${deltaHtml}</td>
          <td class="finals-num"><strong>${Number(s.avg) > 0 ? Number(s.avg).toFixed(2) : '—'}</strong></td>
          <td><span class="finals-year-pill ${isLow ? 'low' : ''}">${escapeHtml(projected)}</span></td>
        </tr>
      `;
    }).join('');

    tblBox.innerHTML = `
      <table class="finals-table">
        <thead>
          <tr>
            <th>Предмет</th>
            ${cols.map((c) => `<th>${escapeHtml(c)}</th>`).join('')}
            <th>Динамика</th>
            <th>Текущий</th>
            <th>Итог / Год</th>
          </tr>
        </thead>
        <tbody>${rowsHtml}</tbody>
      </table>
    `;
  }

  function renderSubjectsAndDates() {
    renderMarksDynamicsChart();
    renderFinalsSubtab();

    const box = document.getElementById('marks-subjects-list');
    box.innerHTML = '';
    const subjects = storeData.subjectMarks || [];
    const { five: defaultGoal } = getGpaThresholds();

    subjects.forEach((s) => {
      const baseMarks = (s.marks || []).map((m) => ({ value: Number(m.value), weight: Math.max(1, Number(m.weight) || 1), sim: false }));
      let simMarks = baseMarks.map((m) => Object.assign({}, m));
      let goal = defaultGoal;
      let addWeight = 1;
      const card = document.createElement('div');
      card.className = 'surface-card subj-card';

      const periods = s.periods || [];
      let periodStripHtml = '';
      if (periods.length > 0 || s.yearMark) {
        const pPills = periods.map((p) => {
          const shortTitle = String(p.title || '').replace(/четверть/i, 'четв.').replace(/триместр/i, 'трим.');
          const val = p.avg > 0 ? p.avg.toFixed(2) : (p.fixedValue || '—');
          return `<span class="period-pill ${p.isCurrent ? 'current' : ''}">${escapeHtml(shortTitle)}: ${escapeHtml(val)}</span>`;
        }).join('');
        let deltaBadge = '';
        if (periods.length >= 2) {
          const prev = periods[periods.length - 2];
          const cur = periods[periods.length - 1];
          if (prev && cur && prev.avg > 0 && cur.avg > 0) {
            const diff = cur.avg - prev.avg;
            deltaBadge = `<span class="period-delta ${diff < 0 ? 'down' : 'up'}">${diff >= 0 ? '+' : ''}${diff.toFixed(2)}</span>`;
          }
        }
        const yearBadge = s.yearMark ? `<span class="period-pill">Год: ${escapeHtml(s.yearMark)}</span>` : '';
        periodStripHtml = `<div class="period-strip">${pPills}${deltaBadge}${yearBadge}</div>`;
      }

      const redraw = () => {
        let sum = 0, wSum = 0;
        simMarks.forEach((m) => { sum += m.value * m.weight; wSum += m.weight; });
        const curAvg = wSum ? (sum / wSum) : (Number(s.avg) || 0);
        const curAvgStr = curAvg > 0 ? curAvg.toFixed(2) : '—';
        const targetMark = goal >= 4.0 ? 5 : 4;
        const needed = calcNeeded(simMarks, goal, targetMark, addWeight);
        const reached = needed === 0;
        const hint = reached
          ? `Цель ${goal.toFixed(2)} достигнута`
          : (needed != null ? `До ${goal.toFixed(2)}: ещё ${needed}×«${targetMark}» (вес ×${addWeight})` : 'Недостижимо одной оценкой');
        const isDirty = simMarks.length !== baseMarks.length || simMarks.some((m, i) => m.sim || !baseMarks[i] || m.value !== baseMarks[i].value || m.weight !== baseMarks[i].weight);
        const goalPresets = Array.from(new Set([4.50, 4.60, 4.65, defaultGoal, 4.00])).sort((a, b) => b - a);
        const sparkSvg = buildMiniSparklineSvg(simMarks);

        card.innerHTML = `
          <div class="panel-head" style="margin:0;">
            <strong>${escapeHtml(s.subjectName)}</strong>
            <div class="subj-top-right">
              ${sparkSvg}
              <span class="mono" style="font-size:15px;font-weight:600;${curAvg > 0 && curAvg < getGpaThresholds().four ? 'color:var(--red);' : ''}">${curAvgStr}</span>
            </div>
          </div>
          ${periodStripHtml}
          <div class="mark-chips">
            ${simMarks.map((m, idx) => `<span class="mark-chip ${m.value <= 3 ? 'mark-low' : ''} ${m.sim ? 'mark-sim' : ''}" data-rm="${idx}" title="Нажмите, чтобы убрать">${escapeHtml(m.value)}${m.weight > 1 ? '×' + m.weight : ''}</span>`).join('')}
            <button class="pill-btn pill-btn-sm" data-add="5">+5</button>
            <button class="pill-btn pill-btn-sm" data-add="4">+4</button>
            <button class="pill-btn pill-btn-sm" data-add="3">+3</button>
            <button class="pill-btn pill-btn-sm" data-add="2">+2</button>
            ${isDirty ? '<button class="pill-btn pill-btn-sm" data-reset-sim="1">Сброс</button>' : ''}
          </div>
          <div class="calc-section">
            <div class="calc-row">
              <span class="calc-hint ${reached ? 'reached' : ''}">${escapeHtml(hint)}</span>
            </div>
            <div class="calc-row">
              <div class="calc-group">
                <span class="muted" style="font-size:11px;margin-right:2px;">Вес:</span>
                ${[1, 2, 3, 5].map((w) => `<button class="pill-btn pill-btn-sm ${addWeight === w ? 'active' : ''}" data-w="${w}">×${w}</button>`).join('')}
              </div>
              <div class="calc-group">
                <span class="muted" style="font-size:11px;margin-right:2px;">Цель:</span>
                ${goalPresets.map((g) => `<button class="pill-btn pill-btn-sm ${Math.abs(goal - g) < 0.005 ? 'active' : ''}" data-goal="${g.toFixed(2)}">${g.toFixed(2)}</button>`).join('')}
              </div>
            </div>
          </div>
        `;
        card.querySelectorAll('[data-rm]').forEach((el) => {
          el.onclick = () => { simMarks.splice(Number(el.dataset.rm), 1); redraw(); };
        });
        card.querySelectorAll('[data-add]').forEach((el) => {
          el.onclick = () => { simMarks.push({ value: Number(el.dataset.add), weight: addWeight, sim: true }); redraw(); };
        });
        const rst = card.querySelector('[data-reset-sim]');
        if (rst) {
          rst.onclick = () => { simMarks = baseMarks.map((m) => Object.assign({}, m)); redraw(); };
        }
        card.querySelectorAll('[data-goal]').forEach((el) => {
          el.onclick = () => { goal = Number(el.dataset.goal); redraw(); };
        });
        card.querySelectorAll('[data-w]').forEach((el) => {
          el.onclick = () => { addWeight = Number(el.dataset.w); redraw(); };
        });
      };
      redraw();
      box.appendChild(card);
    });

    const datesBox = document.getElementById('marks-dates-list');
    datesBox.innerHTML = (storeData.marks || []).map((m) => `
      <div class="surface-card" style="padding:12px 14px;display:flex;justify-content:space-between;align-items:center;">
        <div>
          <strong>${escapeHtml(m.subjectName)}</strong>${Number(m.weight) > 1 ? ` <span class="tag-mini">×${Number(m.weight)}</span>` : ''}
          <div class="muted">${escapeHtml(m.comment || 'Оценка')} · ${escapeHtml(m.date)}</div>
        </div>
        <span class="mono" style="font-size:16px;font-weight:600;${Number(m.value) <= 3 ? 'color:var(--red);' : ''}">${escapeHtml(m.value)}</span>
      </div>
    `).join('') || '<div class="muted">Оценок пока нет</div>';
  }

  function renderAttendancePanel() {
    const kpiBox = document.getElementById('visits-kpi');
    const listBox = document.getElementById('visits-list');
    const srcBadge = document.getElementById('visits-source-badge');
    if (!kpiBox || !listBox) return;

    const att = buildAttendanceMetrics();
    if (srcBadge) {
      srcBadge.textContent = att.visits.length > 0 ? 'Проходная + уроки' : 'По урокам';
    }

    kpiBox.innerHTML = `
      <div class="visit-stat-pill"><strong>${att.attendancePct != null ? att.attendancePct + '%' : '—'}</strong><span>Посещаемость</span></div>
      <div class="visit-stat-pill"><strong>${att.visits.length}</strong><span>Записей входа</span></div>
      <div class="visit-stat-pill"><strong style="${att.missedCount > 0 ? 'color:var(--red);' : ''}">${att.missedCount}</strong><span>Пропущено уроков</span></div>
    `;

    const rows = [];
    for (const v of att.visits) {
      rows.push(`
        <div class="visit-row ${v.isWarning ? 'visit-warn' : ''}">
          <span class="mono muted">${escapeHtml(v.date.slice(5))}</span>
          <strong class="mono">${escapeHtml(v.inTime)} – ${escapeHtml(v.outTime)}</strong>
          <span class="mono muted">${escapeHtml(v.duration)}</span>
          <span class="visit-note" title="${escapeHtml(v.building)} · ${escapeHtml(v.note)}">${escapeHtml(v.isWarning ? v.note : v.building)}</span>
        </div>
      `);
    }
    if (att.missedLessons.length > 0) {
      for (const ml of att.missedLessons.slice(0, 6)) {
        rows.push(`
          <div class="visit-row visit-warn">
            <span class="mono muted">${escapeHtml(lessonDayKey(ml.start).slice(5))}</span>
            <strong>${escapeHtml(ml.subjectName)}</strong>
            <span class="mono muted">${formatTimeHm(ml.start)}</span>
            <span class="visit-note">Пропуск урока</span>
          </div>
        `);
      }
    }
    listBox.innerHTML = rows.length
      ? rows.join('')
      : '<div class="muted" style="padding:10px 0;">Записей проходной и пропусков за последние 30 дней нет</div>';
  }

  function syncBellPresetButtons() {
    document.querySelectorAll('.bell-preset-btn').forEach((b) => {
      b.classList.toggle('active', b.dataset.preset === cfg.bellPreset);
    });
  }

  function renderProfileAndBells() {
    const prof = storeData.profile || {};
    const { five: th5 } = getGpaThresholds();
    const presetLabel = (BELL_PRESETS[cfg.bellPreset] && BELL_PRESETS[cfg.bellPreset].label) || 'Свои звонки';
    const rankLine = storeData.ranking && storeData.ranking.place
      ? `<div><strong>Рейтинг класса:</strong> <span class="mono">#${storeData.ranking.place}${storeData.ranking.total ? ' из ' + storeData.ranking.total : ''}</span></div>`
      : '';
    const mealLine = storeData.mealBalance && typeof storeData.mealBalance.balanceRub === 'number'
      ? `<div><strong>Баланс питания:</strong> <span class="mono">${storeData.mealBalance.balanceRub} ₽</span></div>`
      : '';

    document.getElementById('profile-summary').innerHTML = `
      <div><strong>Ученик:</strong> ${escapeHtml(prof.name || '—')}</div>
      <div><strong>Класс:</strong> ${escapeHtml(prof.className || '—')}</div>
      <div><strong>Школа:</strong> ${escapeHtml(prof.school || '—')}</div>
      ${rankLine}
      ${mealLine}
      <div><strong>Порог пятёрки:</strong> <span class="mono">${th5.toFixed(2)}</span> · <strong>Звонки:</strong> ${escapeHtml(presetLabel)}</div>
      <div class="muted">Уроков в кэше: ${storeData.lessons.length} · Заданий: ${storeData.homeworks.length} · Оценок: ${storeData.marks.length} · Визитов: ${(storeData.visits || []).length}</div>
    `;

    syncBellPresetButtons();
    const editor = document.getElementById('bells-editor');
    editor.innerHTML = bells.map((b, i) => `
      <div class="bell-row">
        <span class="mono muted">Урок ${b.num}</span>
        <input class="bell-start mono" data-i="${i}" value="${escapeHtml(b.start)}" />
        <input class="bell-end mono" data-i="${i}" value="${escapeHtml(b.end)}" />
      </div>
    `).join('');

    renderAttendancePanel();
  }

  async function handleExportIcs(triggerBtn) {
    const ics = window.MySchoolAPI.buildWeekIcs(storeData.lessons, selectedDate);
    if (!ics || ics.count === 0) {
      openModal('Экспорт .ics', '<p>На выбранной неделе нет уроков для экспорта в календарь.</p>');
      return;
    }
    const res = await window.myschool.saveIcs({ filename: ics.filename, content: ics.content });
    if (res && res.ok) {
      if (triggerBtn) {
        const prev = triggerBtn.textContent;
        triggerBtn.textContent = 'Сохранено';
        setTimeout(() => { triggerBtn.textContent = prev; }, 1400);
      }
    } else if (res && !res.cancelled) {
      openModal('Ошибка экспорта', `<p>${escapeHtml(res.error || 'Не удалось сохранить файл .ics.')}</p>`);
    }
  }

  function renderSettingsDetail() {
    const box = document.getElementById('settings-detail');
    if (activeSettingsCat === 'appearance') {
      const { five: th5 } = getGpaThresholds();
      box.innerHTML = `
        <h3>Вид, плотность и порог балла</h3>
        <div class="setting-row">
          <span>Режим уроков</span>
          <div class="segmented segmented-sm">
            <button class="seg-btn ${cfg.lessonsView === 'bubbles' ? 'active' : ''}" data-lv="bubbles">Пузыри</button>
            <button class="seg-btn ${cfg.lessonsView === 'cable' ? 'active' : ''}" data-lv="cable">Лента</button>
            <button class="seg-btn ${cfg.lessonsView === 'list' ? 'active' : ''}" data-lv="list">Список</button>
          </div>
        </div>
        <div class="setting-row">
          <span>Плотность интерфейса</span>
          <div class="segmented segmented-sm">
            <button class="seg-btn ${cfg.density === 'comfortable' ? 'active' : ''}" data-dn="comfortable">Стандартная</button>
            <button class="seg-btn ${cfg.density === 'compact' ? 'active' : ''}" data-dn="compact">Компактная</button>
          </div>
        </div>
        <div class="setting-row">
          <span>Порог отличника (цель на «5»)</span>
          <div class="setting-control-group">
            <div class="segmented segmented-sm">
              ${[4.50, 4.60, 4.65, 4.70].map((v) => `<button class="seg-btn ${Math.abs(th5 - v) < 0.005 ? 'active' : ''}" data-th="${v.toFixed(2)}">${v.toFixed(2)}</button>`).join('')}
            </div>
            <input id="s-gpa-custom" class="mono" type="number" step="0.05" min="4.50" max="4.90" value="${th5.toFixed(2)}" style="width:78px;height:30px;padding:0 8px;font-size:12px;" />
          </div>
        </div>
        <div class="setting-row"><span>Показывать радар контрольных на Главной</span><label class="switch"><input type="checkbox" id="s-tests" ${cfg.showUpcomingTests ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Показывать посещаемость на Главной</span><label class="switch"><input type="checkbox" id="s-att" ${cfg.showAttendance ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Авто-поиск ГДЗ в заданиях (прямой переход на GDZ.ru в браузере)</span><label class="switch"><input type="checkbox" id="s-gdz" ${cfg.showGdzHelper ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row">
          <span>Класс для ГДЗ (0 = авто из профиля)</span>
          <input id="s-gdz-grade" class="mono" type="number" min="0" max="11" value="${Number(cfg.gdzGradeOverride) || 0}" style="width:72px;height:30px;padding:0 8px;font-size:12px;" />
        </div>
        <div class="setting-row">
          <span>Сохранённые учебники GDZ.ru</span>
          <button id="s-gdz-clear" class="pill-btn pill-btn-sm">Сбросить</button>
        </div>
        <div class="setting-row"><span>Маскот Люм в боковой панели</span><label class="switch"><input type="checkbox" id="s-mascot" ${cfg.showMascot ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Сворачивать в трей при закрытии</span><label class="switch"><input type="checkbox" id="s-tray" ${cfg.minimizeToTray ? 'checked' : ''}><span class="switch-track"></span></label></div>
      `;
      box.querySelectorAll('[data-lv]').forEach((b) => { b.onclick = () => { cfg.lessonsView = b.dataset.lv; saveCfg(); applyClasses(); renderSettingsDetail(); renderLessons(); }; });
      box.querySelectorAll('[data-dn]').forEach((b) => { b.onclick = () => { cfg.density = b.dataset.dn; saveCfg(); applyClasses(); renderSettingsDetail(); }; });
      const applyThreshold = (val) => {
        const clamped = Number(Math.max(4.50, Math.min(4.90, Number(val) || 4.65)).toFixed(2));
        cfg.gpaThreshold = clamped;
        saveCfg();
        renderSettingsDetail();
        renderHome();
        renderSubjectsAndDates();
        renderProfileAndBells();
      };
      box.querySelectorAll('[data-th]').forEach((b) => { b.onclick = () => applyThreshold(b.dataset.th); });
      document.getElementById('s-gpa-custom').onchange = (e) => applyThreshold(e.target.value);
      document.getElementById('s-tests').onchange = (e) => { cfg.showUpcomingTests = e.target.checked; saveCfg(); renderHome(); };
      document.getElementById('s-att').onchange = (e) => { cfg.showAttendance = e.target.checked; saveCfg(); renderHome(); };
      document.getElementById('s-gdz').onchange = (e) => { cfg.showGdzHelper = e.target.checked; saveCfg(); renderHomeworks(); };
      document.getElementById('s-gdz-grade').onchange = (e) => { cfg.gdzGradeOverride = Math.max(0, Math.min(11, Math.round(Number(e.target.value) || 0))); saveCfg(); renderHomeworks(); };
      document.getElementById('s-gdz-clear').onclick = () => {
        cfg.gdzAuthors = {};
        cfg.gdzBooks = {};
        cfg.gdzBookTitles = {};
        saveCfg();
        renderHomeworks();
        const btn = document.getElementById('s-gdz-clear');
        if (btn) { btn.textContent = 'Сброшено'; setTimeout(() => { btn.textContent = 'Сбросить'; }, 1200); }
      };
      document.getElementById('s-mascot').onchange = (e) => { cfg.showMascot = e.target.checked; document.getElementById('sidebar-mascot-card').classList.toggle('hidden', !cfg.showMascot); saveCfg(); };
      document.getElementById('s-tray').onchange = (e) => { cfg.minimizeToTray = e.target.checked; saveCfg(); };
    } else if (activeSettingsCat === 'effects') {
      box.innerHTML = `
        <h3>Эффекты и производительность</h3>
        <div class="setting-row"><span>Эффект Liquid Glass</span><label class="switch"><input type="checkbox" id="s-glass" ${cfg.effects.liquidGlassEnabled ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Анимации интерфейса</span><label class="switch"><input type="checkbox" id="s-anim" ${cfg.effects.animationsEnabled ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Притягивание звёзд в 3D-оценках</span><label class="switch"><input type="checkbox" id="s-bh" ${cfg.effects.blackHoleStarsEnabled ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Профиль производительности</span><div class="segmented segmented-sm"><button class="seg-btn ${cfg.performance === 'AUTO' ? 'active' : ''}" data-pf="AUTO">Авто</button><button class="seg-btn ${cfg.performance === 'HIGH' ? 'active' : ''}" data-pf="HIGH">Макс</button><button class="seg-btn ${cfg.performance === 'ECO' ? 'active' : ''}" data-pf="ECO">Эко</button></div></div>
      `;
      document.getElementById('s-glass').onchange = (e) => { cfg.effects.liquidGlassEnabled = e.target.checked; document.body.classList.toggle('glass-on', e.target.checked); saveCfg(); };
      document.getElementById('s-anim').onchange = (e) => { cfg.effects.animationsEnabled = e.target.checked; syncWeatherLoop(); saveCfg(); };
      document.getElementById('s-bh').onchange = (e) => { cfg.effects.blackHoleStarsEnabled = e.target.checked; saveCfg(); };
      box.querySelectorAll('[data-pf]').forEach((b) => { b.onclick = () => { cfg.performance = b.dataset.pf; syncWeatherLoop(); saveCfg(); renderSettingsDetail(); }; });
    } else if (activeSettingsCat === 'weather') {
      box.innerHTML = `
        <h3>Погода поверх интерфейса</h3>
        <div class="setting-row"><span>Тип частиц</span><div class="segmented segmented-sm">${[['off', 'Выкл'], ['snow', 'Снег'], ['rain', 'Дождь'], ['sakura', 'Лепестки']].map(([k, l]) => `<button class="seg-btn ${cfg.weather.type === k ? 'active' : ''}" data-wt="${k}">${l}</button>`).join('')}</div></div>
        <div class="setting-row"><span>Количество (<span id="w-cnt-val" class="mono">${cfg.weather.count}</span>)</span><input type="range" id="w-cnt" min="10" max="120" value="${cfg.weather.count}"></div>
        <div class="setting-row"><span>Скорость (<span id="w-spd-val" class="mono">${cfg.weather.speed.toFixed(1)}</span>×)</span><input type="range" id="w-spd" min="0.3" max="2.5" step="0.1" value="${cfg.weather.speed}"></div>
        <div class="setting-row"><span>Размер (<span id="w-sz-val" class="mono">${cfg.weather.size.toFixed(1)}</span>×)</span><input type="range" id="w-sz" min="0.4" max="2.2" step="0.1" value="${cfg.weather.size}"></div>
        <div class="setting-row"><span>Яркость (<span id="w-br-val" class="mono">${Math.round(cfg.weather.brightness * 100)}</span>%)</span><input type="range" id="w-br" min="0.15" max="1.0" step="0.05" value="${cfg.weather.brightness}"></div>
      `;
      box.querySelectorAll('[data-wt]').forEach((b) => { b.onclick = () => { cfg.weather.type = b.dataset.wt; saveCfg(); syncWeatherLoop(); renderSettingsDetail(); }; });
      document.getElementById('w-cnt').oninput = (e) => { cfg.weather.count = Number(e.target.value); document.getElementById('w-cnt-val').textContent = String(cfg.weather.count); };
      document.getElementById('w-cnt').onchange = () => saveCfg();
      document.getElementById('w-spd').oninput = (e) => { cfg.weather.speed = Number(e.target.value); document.getElementById('w-spd-val').textContent = cfg.weather.speed.toFixed(1); };
      document.getElementById('w-spd').onchange = () => saveCfg();
      document.getElementById('w-sz').oninput = (e) => { cfg.weather.size = Number(e.target.value); document.getElementById('w-sz-val').textContent = cfg.weather.size.toFixed(1); };
      document.getElementById('w-sz').onchange = () => saveCfg();
      document.getElementById('w-br').oninput = (e) => { cfg.weather.brightness = Number(e.target.value); document.getElementById('w-br-val').textContent = String(Math.round(cfg.weather.brightness * 100)); };
      document.getElementById('w-br').onchange = () => saveCfg();
    } else if (activeSettingsCat === 'network') {
      box.innerHTML = `
        <h3>Сеть, VPN и фоновая синхронизация</h3>
        <div class="setting-row"><span>Маршрут</span><div class="segmented segmented-sm">${[['AUTO', 'Авто'], ['VPN_COMPAT', 'VPN'], ['CUSTOM_PROXY', 'Прокси']].map(([k, l]) => `<button class="seg-btn ${cfg.network.routeMode === k ? 'active' : ''}" data-rt="${k}">${l}</button>`).join('')}</div></div>
        <div class="setting-row"><span>Хост прокси</span><input id="n-host" value="${escapeHtml(cfg.network.proxyHost || '')}" placeholder="127.0.0.1"></div>
        <div class="setting-row"><span>Порт прокси</span><input id="n-port" type="number" min="1" max="65535" value="${Number(cfg.network.proxyPort) || 8080}" style="width:110px;"></div>
        <div class="setting-row"><span>Использовать SOCKS5 вместо HTTP</span><label class="switch"><input type="checkbox" id="n-socks" ${cfg.network.proxyIsSocks ? 'checked' : ''}><span class="switch-track"></span></label></div>
        <div class="setting-row"><span>Интервал фоновой проверки (<span id="n-bg-val" class="mono">${cfg.network.bgSyncMinutes}</span> мин)</span><input type="range" id="n-bg" min="2" max="30" value="${cfg.network.bgSyncMinutes}"></div>
      `;
      box.querySelectorAll('[data-rt]').forEach((b) => { b.onclick = () => { cfg.network.routeMode = b.dataset.rt; window.myschool.setProxy(cfg.network); saveCfg(); renderSettingsDetail(); }; });
      document.getElementById('n-host').onchange = (e) => { cfg.network.proxyHost = e.target.value.trim(); window.myschool.setProxy(cfg.network); saveCfg(); };
      document.getElementById('n-port').onchange = (e) => { cfg.network.proxyPort = Math.max(1, Math.min(65535, Number(e.target.value) || 8080)); window.myschool.setProxy(cfg.network); saveCfg(); };
      document.getElementById('n-socks').onchange = (e) => { cfg.network.proxyIsSocks = e.target.checked; window.myschool.setProxy(cfg.network); saveCfg(); };
      document.getElementById('n-bg').oninput = (e) => {
        cfg.network.bgSyncMinutes = Number(e.target.value);
        document.getElementById('n-bg-val').textContent = String(cfg.network.bgSyncMinutes);
      };
      document.getElementById('n-bg').onchange = () => { saveCfg(); restartBgSync(); };
    } else if (activeSettingsCat === 'watch') {
      box.innerHTML = `
        <h3>Смарт-часы Wear OS (вход по Wi-Fi в 1 клик)</h3>
        <div class="muted" style="margin-bottom:12px;">Откройте <b>MySchool Watch</b> на часах Wear OS и нажмите «Вход по Wi-Fi». Убедитесь, что ПК и часы в одной сети Wi-Fi.</div>
        <div class="setting-row"><span>Автопоиск часов (порт 8788)</span><button id="w-discover" class="btn-secondary">Найти часы в Wi-Fi</button></div>
        <div class="setting-row"><span>IP-адрес часов</span><input id="w-ip" placeholder="192.168.0.74" /></div>
        <div class="setting-row"><span>4-значный PIN с экрана часов</span><input id="w-pin" maxlength="6" placeholder="0000" style="width:120px;" /></div>
        <div class="btn-row" style="display:flex;gap:8px;margin-top:10px;">
          <button id="w-send" class="btn-primary">Передать аккаунт на часы</button>
        </div>
        <div id="w-status" class="muted" style="margin-top:10px;">Готово к подключению.</div>
      `;
      const statusEl = document.getElementById('w-status');
      const ipInput = document.getElementById('w-ip');
      const pinInput = document.getElementById('w-pin');
      document.getElementById('w-discover').onclick = async () => {
        statusEl.textContent = 'Сканирование локальной сети Wi-Fi...';
        const res = await window.myschool.discoverWatch({ port: 8788 });
        if (res && res.ok && res.ip) {
          ipInput.value = res.ip;
          statusEl.textContent = `Часы найдены: ${res.ip}. Введите 4-значный PIN с экрана часов.`;
        } else {
          statusEl.textContent = (res && res.error) || 'Часы не найдены в локальной сети.';
        }
      };
      document.getElementById('w-send').onclick = async () => {
        statusEl.textContent = 'Передача сессии на часы...';
        const res = await window.myschool.pairWatch({
          ip: ipInput.value,
          port: 8788,
          pin: pinInput.value
        });
        if (res && res.ok) {
          statusEl.textContent = res.message || 'Вход передан на часы.';
        } else {
          statusEl.textContent = (res && res.error) || 'Не удалось передать аккаунт на часы.';
        }
      };
    } else {
      box.innerHTML = `
        <h3>Конфиги JSON и горячие клавиши</h3>
        <div class="btn-row" style="display:flex;gap:8px;flex-wrap:wrap;">
          <button id="c-export" class="btn-secondary">Скопировать JSON</button>
          <button id="c-import" class="btn-secondary">Применить JSON из поля</button>
          <button id="c-reset" class="btn-secondary">Сбросить настройки</button>
          <button id="c-shortcuts" class="btn-secondary">Горячие клавиши (?)</button>
        </div>
        <textarea id="c-json" rows="7" class="mono" placeholder="Вставьте JSON конфига..."></textarea>
        <div class="muted">Горячие клавиши: Ctrl+K — быстрый поиск · ? — справка клавиш · 1–6 — разделы · R — обновить</div>
      `;
      document.getElementById('c-json').value = JSON.stringify(cfg, null, 2);
      document.getElementById('c-export').onclick = () => { navigator.clipboard.writeText(JSON.stringify(cfg, null, 2)); openModal('Конфиг JSON', '<p>Скопировано в буфер обмена.</p>'); };
      document.getElementById('c-shortcuts').onclick = () => openShortcutsModal();
      document.getElementById('c-import').onclick = () => {
        try {
          const parsed = JSON.parse(document.getElementById('c-json').value);
          cfg = mergeConfig(DEFAULT_CFG, parsed);
          window.myschool.setProxy(cfg.network);
          saveCfg(); applyClasses(); syncWeatherLoop(); renderSettingsDetail(); renderHome(); renderLessons(); renderSubjectsAndDates(); renderProfileAndBells();
          openModal('Конфиг применён', '<p>Настройки обновлены.</p>');
        } catch { openModal('Ошибка JSON', '<p>Проверьте корректность формата JSON.</p>'); }
      };
      document.getElementById('c-reset').onclick = () => {
        cfg = JSON.parse(JSON.stringify(DEFAULT_CFG));
        window.myschool.setProxy(cfg.network);
        saveCfg(); applyClasses(); syncWeatherLoop(); renderSettingsDetail(); renderHome(); renderLessons(); renderSubjectsAndDates(); renderProfileAndBells();
      };
    }
  }

  function saveCfg() { window.myschool.writeStore('config', cfg); }
  function applyClasses() {
    document.body.classList.toggle('glass-on', Boolean(cfg.effects.liquidGlassEnabled));
    document.body.classList.toggle('density-compact', cfg.density === 'compact');
    document.getElementById('sidebar-mascot-card').classList.toggle('hidden', !cfg.showMascot);
    document.querySelectorAll('#lessons-view-seg .seg-btn').forEach((x) => {
      x.classList.toggle('active', x.dataset.view === cfg.lessonsView);
    });
  }

  let weatherRaf = null;
  let weatherCtx = null;
  let weatherCanvas = null;
  let weatherDrops = null;

  function shouldRunWeather() {
    return cfg.weather.type !== 'off' && cfg.effects.animationsEnabled && cfg.performance !== 'ECO';
  }

  function syncWeatherLoop() {
    if (!weatherCanvas || !weatherCtx) return;
    if (shouldRunWeather()) {
      if (!weatherRaf) weatherRaf = requestAnimationFrame(tickWeather);
    } else {
      if (weatherRaf) {
        cancelAnimationFrame(weatherRaf);
        weatherRaf = null;
      }
      weatherCtx.clearRect(0, 0, weatherCanvas.width, weatherCanvas.height);
    }
  }

  function tickWeather() {
    weatherRaf = null;
    if (!shouldRunWeather()) {
      weatherCtx.clearRect(0, 0, weatherCanvas.width, weatherCanvas.height);
      return;
    }
    weatherCtx.clearRect(0, 0, weatherCanvas.width, weatherCanvas.height);
    const cap = Math.min(weatherDrops.length, cfg.weather.count || 48);
    const sz = Math.max(0.4, Math.min(2.2, Number(cfg.weather.size) || 1.0));
    const br = Math.max(0.15, Math.min(1.0, Number(cfg.weather.brightness) || 0.78));
    weatherCtx.fillStyle = `rgba(255,255,255,${(br * 0.75).toFixed(2)})`;
    for (let i = 0; i < cap; i++) {
      const d = weatherDrops[i];
      d.y = (d.y + d.vy * (cfg.weather.speed || 1) * (cfg.weather.type === 'rain' ? 3 : 1)) % 1.02;
      if (cfg.weather.type === 'sakura') {
        d.x = (d.x + Math.sin(d.y * 8 + i) * 0.0005 + 1) % 1;
      }
      const x = d.x * weatherCanvas.width, y = d.y * weatherCanvas.height;
      if (cfg.weather.type === 'rain') {
        weatherCtx.fillRect(x, y, 1.2 * sz, 13 * sz);
      } else if (cfg.weather.type === 'sakura') {
        weatherCtx.save();
        weatherCtx.translate(x, y);
        weatherCtx.rotate(d.y * 6 + i);
        weatherCtx.beginPath();
        weatherCtx.ellipse(0, 0, 3.2 * sz, 1.4 * sz, 0, 0, Math.PI * 2);
        weatherCtx.fill();
        weatherCtx.restore();
      } else {
        weatherCtx.beginPath();
        weatherCtx.arc(x, y, 2.0 * sz, 0, Math.PI * 2);
        weatherCtx.fill();
      }
    }
    weatherRaf = requestAnimationFrame(tickWeather);
  }

  function startWeatherLoop() {
    weatherCanvas = document.getElementById('weather-canvas');
    weatherCtx = weatherCanvas.getContext('2d');
    weatherDrops = Array.from({ length: 120 }, () => ({ x: Math.random(), y: Math.random(), vy: 0.002 + Math.random() * 0.004 }));
    const resize = () => { weatherCanvas.width = window.innerWidth; weatherCanvas.height = window.innerHeight; };
    resize();
    window.addEventListener('resize', resize);
    syncWeatherLoop();
  }

  async function refreshDataInPlace() {
    if (!sessionAuth || syncInFlight) return;
    syncInFlight = true;
    const label = document.getElementById('sync-status');
    const prevText = label ? label.textContent : '';
    if (label) label.textContent = '...';
    try {
      const fresh = sessionAuth.demo
        ? window.MySchoolAPI.buildDemoData()
        : await window.MySchoolAPI.fetchLiveData(sessionAuth, { data: storeData });
      if (!sessionAuth.demo && fresh.marks.length > storeData.marks.length) {
        window.myschool.notify('Новые оценки', `Получено оценок: ${fresh.marks.length - storeData.marks.length}`);
      }
      storeData = fresh;
      fetchedWeekKeys.clear();
      await window.myschool.writeStore('cache', storeData);
      document.getElementById('offline-badge').classList.add('hidden');
      renderHome();
      renderWeekBar();
      renderLessons();
      renderHomeworks();
      renderSubjectsAndDates();
      renderProfileAndBells();
      const now = new Date();
      if (label) label.textContent = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
    } catch {
      document.getElementById('offline-badge').classList.remove('hidden');
      if (label) label.textContent = prevText;
    } finally {
      syncInFlight = false;
    }
  }

  function restartBgSync() {
    if (bgTimer) clearInterval(bgTimer);
    if (!sessionAuth || sessionAuth.demo) return;
    const ms = Math.max(2, cfg.network.bgSyncMinutes || 5) * 60000;
    bgTimer = setInterval(refreshDataInPlace, ms);
  }

  function openCmdPalette() {
    const pal = document.getElementById('cmd-palette');
    const inp = document.getElementById('cmd-input');
    pal.classList.remove('hidden');
    inp.value = '';
    inp.focus();
    renderCmdResults('');
  }
  function closeCmdPalette() { document.getElementById('cmd-palette').classList.add('hidden'); }
  function renderCmdResults(q) {
    const box = document.getElementById('cmd-results');
    const s = q.trim().toLowerCase();
    const hits = [];
    [['home', 'Главная'], ['lessons', 'Уроки'], ['homeworks', 'Задания'], ['marks', 'Оценки 3D'], ['focus', 'Фокус и визиты'], ['settings', 'Настройки']].forEach(([tab, name]) => {
      if (!s || name.toLowerCase().includes(s)) hits.push({ title: name, meta: 'Раздел', run: () => switchTab(tab) });
    });
    const quickActions = [
      { title: 'Экспорт расписания недели (.ics)', meta: 'Команда', run: () => handleExportIcs(null) },
      { title: 'Итоги и сравнение периодов', meta: 'Оценки', run: () => { switchTab('marks'); document.querySelector('.marks-subtab[data-sub="finals"]').click(); } },
      { title: 'Горячие клавиши (?)', meta: 'Справка', run: () => openShortcutsModal() },
      { title: 'Обновить данные дневника', meta: 'Синхронизация', run: () => refreshDataInPlace() }
    ];
    quickActions.forEach((a) => {
      if (!s || a.title.toLowerCase().includes(s) || a.meta.toLowerCase().includes(s)) hits.push(a);
    });
    storeData.homeworks.forEach((h) => {
      if (!s || h.subjectName.toLowerCase().includes(s) || (h.homework || '').toLowerCase().includes(s)) {
        hits.push({ title: h.subjectName, meta: (h.homework || '').slice(0, 44), run: () => switchTab('homeworks') });
      }
    });
    storeData.subjectMarks.forEach((sm) => {
      if (!s || sm.subjectName.toLowerCase().includes(s)) {
        hits.push({ title: sm.subjectName, meta: `Средний балл: ${Number(sm.avg || 0).toFixed(2)}`, run: () => { switchTab('marks'); document.querySelector('.marks-subtab[data-sub="subjects"]').click(); } });
      }
    });
    box.innerHTML = '';
    hits.slice(0, 12).forEach((h) => {
      const div = document.createElement('div');
      div.className = 'cmd-item';
      div.innerHTML = `<span>${escapeHtml(h.title)}</span><span class="muted">${escapeHtml(h.meta)}</span>`;
      div.onclick = () => { closeCmdPalette(); h.run(); };
      box.appendChild(div);
    });
  }

  async function enterApp(auth) {
    sessionAuth = auth;
    fetchedWeekKeys.clear();
    await window.myschool.writeStore('auth', auth);
    showView('view-loading');
    let dots = 0;
    const dotTimer = setInterval(() => { dots = (dots + 1) % 4; document.getElementById('loading-dots').textContent = '.'.repeat(dots); }, 320);
    document.getElementById('loading-fact').textContent = FACTS[Math.floor(Math.random() * FACTS.length)];
    document.getElementById('loading-bar').style.width = '50%';

    const cached = auth.demo ? null : await window.myschool.readStore('cache');
    try {
      storeData = auth.demo ? window.MySchoolAPI.buildDemoData() : await window.MySchoolAPI.fetchLiveData(auth, { data: cached });
      await window.myschool.writeStore('cache', storeData);
      document.getElementById('offline-badge').classList.add('hidden');
    } catch (err) {
      if (cached && Array.isArray(cached.lessons)) {
        storeData = cached;
        document.getElementById('offline-badge').classList.remove('hidden');
      } else {
        clearInterval(dotTimer);
        sessionAuth = null;
        await window.myschool.writeStore('auth', null);
        showView('view-login');
        const errEl = document.getElementById('login-error');
        errEl.textContent = `Не удалось войти: ${err && err.message ? err.message : 'ошибка сети'}`;
        errEl.classList.remove('hidden');
        return;
      }
    }

    document.getElementById('loading-bar').style.width = '100%';
    clearInterval(dotTimer);
    showView('view-main');

    const now = new Date();
    document.getElementById('sync-status').textContent = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;

    renderHome();
    renderWeekBar();
    renderLessons();
    renderHomeworks();
    renderSubjectsAndDates();
    renderProfileAndBells();
    renderSettingsDetail();
    updateClocks();
    restartBgSync();

    if (!solarHandle) {
      solarHandle = window.Solar3D.mountSolar3D(
        document.getElementById('solar-canvas'),
        document.getElementById('solar-hud'),
        () => storeData.marks,
        () => cfg,
        (planet, mark) => {
          const dr = document.getElementById('solar-drawer');
          dr.classList.remove('hidden');
          document.getElementById('solar-drawer-title').textContent = planet.name;
          document.getElementById('solar-drawer-body').innerHTML = mark
            ? `<p><strong>${escapeHtml(mark.subjectName)}</strong></p><p>Оценка: <strong class="mono">${escapeHtml(mark.value)}</strong> (×${Number(mark.weight) || 1})</p><p class="muted">${escapeHtml(mark.comment || '')}${mark.date ? ' · ' + escapeHtml(mark.date) : ''}</p>`
            : '<p class="muted">Оценок за этот период на планете нет</p>';
        }
      );
      document.getElementById('solar-pause').onclick = (e) => {
        const paused = solarHandle.togglePause();
        e.currentTarget.textContent = paused ? 'Старт' : 'Пауза';
        e.currentTarget.classList.toggle('active', paused);
      };
      document.getElementById('solar-mono').onclick = (e) => {
        const mono = solarHandle.toggleMono();
        e.currentTarget.classList.toggle('active', mono);
      };
      document.getElementById('solar-zoom-in').onclick = () => solarHandle.zoomIn();
      document.getElementById('solar-zoom-out').onclick = () => solarHandle.zoomOut();
      document.getElementById('solar-reset').onclick = () => {
        solarHandle.reset();
        const pauseBtn = document.getElementById('solar-pause');
        if (pauseBtn) { pauseBtn.textContent = 'Пауза'; pauseBtn.classList.remove('active'); }
        document.querySelectorAll('.solar-time-btn').forEach((x) => x.classList.toggle('active', x.dataset.days === '0'));
      };
      document.querySelectorAll('.solar-time-btn').forEach((b) => {
        b.onclick = () => {
          document.querySelectorAll('.solar-time-btn').forEach((x) => x.classList.remove('active'));
          b.classList.add('active');
          solarHandle.setDayOffset(Number(b.dataset.days) || 0);
        };
      });
      document.getElementById('solar-drawer-close').onclick = () => document.getElementById('solar-drawer').classList.add('hidden');
    }
    syncSolarActive();
  }

  // Controls
  document.getElementById('btn-min').onclick = () => window.myschool.minimize();
  document.getElementById('btn-max').onclick = () => window.myschool.maximize();
  document.getElementById('btn-close').onclick = () => window.myschool.close();
  document.getElementById('btn-shortcuts').onclick = () => openShortcutsModal();
  document.getElementById('btn-sync').onclick = () => {
    if (sessionAuth && document.getElementById('view-main').classList.contains('active')) refreshDataInPlace();
  };
  document.getElementById('btn-logout').onclick = async () => {
    sessionAuth = null;
    if (bgTimer) clearInterval(bgTimer);
    fetchedWeekKeys.clear();
    storeData = { profile: {}, lessons: [], homeworks: [], marks: [], subjectMarks: [], visits: [], ranking: null, mealBalance: null, loadedRange: null, holidays: [] };
    selectedLessonId = null;
    focusRunning = false;
    focusRemainingSec = focusPresetMin * 60;
    document.getElementById('focus-toggle').textContent = 'Старт';
    focusStats = normalizeFocusStats(null);
    renderFocusStats();
    updateClocks();
    document.getElementById('offline-badge').classList.add('hidden');
    document.getElementById('solar-drawer').classList.add('hidden');
    switchTab('home');
    if (solarHandle) solarHandle.setActive(false);
    await window.myschool.writeStore('auth', null);
    await window.myschool.writeStore('cache', null);
    await window.myschool.writeStore('focus_stats', null);
    showView('view-login');
  };

  const syncLoginPlatformUi = () => {
    const passBtn = document.getElementById('login-password');
    if (passBtn) passBtn.classList.toggle('hidden', loginDiary === 'mes');
  };
  syncLoginPlatformUi();

  document.querySelectorAll('#login-platform-seg .seg-btn').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('#login-platform-seg .seg-btn').forEach((x) => x.classList.remove('active'));
      b.classList.add('active');
      loginDiary = b.dataset.diary;
      syncLoginPlatformUi();
    };
  });

  const handleOAuth = async (mode) => {
    const errEl = document.getElementById('login-error');
    errEl.classList.add('hidden');
    const res = await window.myschool.openOAuth(loginDiary, mode);
    if (res && res.ok && res.token) {
      enterApp({
        demo: false,
        diary: loginDiary,
        token: res.token,
        refreshToken: res.refreshToken || '',
        clientId: res.clientId || '',
        clientSecret: res.clientSecret || ''
      });
    } else if (res && res.error) {
      errEl.textContent = res.error;
      errEl.classList.remove('hidden');
    }
  };
  document.getElementById('login-oauth').onclick = () => handleOAuth('esia');
  document.getElementById('login-password').onclick = () => handleOAuth('password');
  document.getElementById('login-token').onclick = () => {
    const t = document.getElementById('token-input').value.trim();
    if (t) enterApp({ demo: false, diary: loginDiary, token: t });
  };
  document.getElementById('login-demo').onclick = () => enterApp({ demo: true, diary: 'mes', token: 'demo' });

  document.querySelectorAll('.nav-item[data-tab]').forEach((b) => { b.onclick = () => switchTab(b.dataset.tab); });
  document.querySelectorAll('[data-jump]').forEach((el) => { el.onclick = () => switchTab(el.dataset.jump); });

  document.getElementById('week-prev').onclick = () => {
    selectedDate = new Date(selectedDate.getTime() - 7 * 86400000);
    renderWeekBar();
    renderLessons();
    ensureWeekLoaded(selectedDate);
  };
  document.getElementById('week-next').onclick = () => {
    selectedDate = new Date(selectedDate.getTime() + 7 * 86400000);
    renderWeekBar();
    renderLessons();
    ensureWeekLoaded(selectedDate);
  };
  document.getElementById('week-today').onclick = () => {
    selectedDate = new Date();
    renderWeekBar();
    renderLessons();
  };
  document.getElementById('btn-copy-day').onclick = async () => {
    const key = window.MySchoolAPI.isoDay(selectedDate);
    const dayLessons = storeData.lessons.filter((l) => lessonDayKey(l.start) === key);
    const lines = dayLessons.length
      ? dayLessons.map((l, i) => `${i + 1}. ${formatTimeHm(l.start)}-${formatTimeHm(l.finish)} · ${l.subjectName}${l.room ? ' · каб. ' + l.room : ''}`)
      : ['Уроков нет'];
    const text = `Расписание · ${key}\n${lines.join('\n')}`;
    try { await navigator.clipboard.writeText(text); } catch {}
    const btn = document.getElementById('btn-copy-day');
    const prev = btn.textContent;
    btn.textContent = 'Скопировано';
    setTimeout(() => { btn.textContent = prev; }, 1200);
  };
  document.getElementById('btn-export-ics').onclick = (e) => handleExportIcs(e.currentTarget);
  document.getElementById('btn-profile-ics').onclick = (e) => handleExportIcs(e.currentTarget);

  document.getElementById('btn-copy-hw').onclick = async () => {
    const active = storeData.homeworks.filter((h) => !h.isDone);
    const text = active.length
      ? `Активные домашние задания (${active.length})\n` + active.map((h, i) => `${i + 1}. [${h.date}] ${h.subjectName}: ${h.homework || ''}`).join('\n')
      : 'Домашние задания: все выполнено';
    try { await navigator.clipboard.writeText(text); } catch {}
    const btn = document.getElementById('btn-copy-hw');
    const prev = btn.textContent;
    btn.textContent = 'Скопировано';
    setTimeout(() => { btn.textContent = prev; }, 1200);
  };

  document.querySelectorAll('#lessons-view-seg .seg-btn').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('#lessons-view-seg .seg-btn').forEach((x) => x.classList.remove('active'));
      b.classList.add('active');
      cfg.lessonsView = b.dataset.view; saveCfg(); renderLessons();
    };
  });

  document.querySelectorAll('.hw-filter').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('.hw-filter').forEach((x) => x.classList.remove('active'));
      b.classList.add('active');
      hwFilter = b.dataset.filter; renderHomeworks();
    };
  });
  document.getElementById('hw-search').oninput = (e) => { hwSearch = e.target.value; renderHomeworks(); };

  document.querySelectorAll('.marks-subtab').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('.marks-subtab').forEach((x) => x.classList.remove('active'));
      document.querySelectorAll('.marks-subpane').forEach((p) => p.classList.remove('active'));
      b.classList.add('active');
      document.getElementById(`marks-sub-${b.dataset.sub}`).classList.add('active');
      if (b.dataset.sub === 'subjects') renderMarksDynamicsChart();
      if (b.dataset.sub === 'finals') renderFinalsSubtab();
      syncSolarActive();
    };
  });

  document.querySelectorAll('.settings-nav-btn').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('.settings-nav-btn').forEach((x) => x.classList.remove('active'));
      b.classList.add('active');
      activeSettingsCat = b.dataset.cat; renderSettingsDetail();
    };
  });

  // Focus & Bell Presets controls
  document.getElementById('btn-open-focus').onclick = () => switchTab('focus');
  document.getElementById('btn-focus-mini').onclick = () => switchTab('focus');
  const toggleFocusTimer = () => {
    if (focusRemainingSec === 0) focusRemainingSec = focusPresetMin * 60;
    focusRunning = !focusRunning;
    document.getElementById('focus-toggle').textContent = focusRunning ? 'Пауза' : 'Старт';
    updateClocks();
  };
  document.getElementById('focus-toggle').onclick = toggleFocusTimer;
  document.getElementById('focus-reset').onclick = () => {
    focusRunning = false;
    focusRemainingSec = focusPresetMin * 60;
    document.getElementById('focus-toggle').textContent = 'Старт';
    updateClocks();
  };
  document.querySelectorAll('.focus-preset').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('.focus-preset').forEach((x) => x.classList.remove('active'));
      b.classList.add('active');
      focusRunning = false;
      focusPresetMin = Number(b.dataset.min);
      focusRemainingSec = focusPresetMin * 60;
      document.getElementById('focus-toggle').textContent = 'Старт';
      updateClocks();
    };
  });
  document.getElementById('focus-custom-apply').onclick = () => {
    const raw = Number(document.getElementById('focus-custom-min').value);
    if (!Number.isFinite(raw) || raw < 1) return;
    const clamped = Math.max(1, Math.min(180, Math.round(raw)));
    document.querySelectorAll('.focus-preset').forEach((x) => x.classList.remove('active'));
    focusRunning = false;
    focusPresetMin = clamped;
    focusRemainingSec = clamped * 60;
    document.getElementById('focus-toggle').textContent = 'Старт';
    updateClocks();
  };

  document.querySelectorAll('.bell-preset-btn').forEach((b) => {
    b.onclick = () => {
      const presetId = b.dataset.preset;
      const preset = BELL_PRESETS[presetId];
      if (!preset) return;
      cfg.bellPreset = presetId;
      bells = JSON.parse(JSON.stringify(preset.bells));
      saveCfg();
      window.myschool.writeStore('bells', bells);
      renderProfileAndBells();
      updateClocks();
    };
  });

  document.getElementById('bells-save').onclick = () => {
    const starts = document.querySelectorAll('.bell-start');
    const ends = document.querySelectorAll('.bell-end');
    const hhmmRe = /^([01]?\d|2[0-3]):[0-5]\d$/;
    const nextBells = [];
    for (let i = 0; i < bells.length; i++) {
      const s = starts[i].value.trim();
      const e = ends[i].value.trim();
      if (!hhmmRe.test(s) || !hhmmRe.test(e) || parseMin(s) >= parseMin(e)) {
        openModal('Ошибка формата', `<p>Проверьте время для урока ${bells[i].num} (формат ЧЧ:ММ, начало раньше конца).</p>`);
        return;
      }
      nextBells.push({ num: bells[i].num, start: s, end: e });
    }
    bells = nextBells;
    cfg.bellPreset = 'CUSTOM';
    saveCfg();
    window.myschool.writeStore('bells', bells);
    renderProfileAndBells();
    updateClocks();
    openModal('Звонки сохранены', '<p>Расписание звонков обновлено.</p>');
  };

  // Command palette + keyboard shortcuts + resize relayout
  let lessonsResizeTimer = null;
  window.addEventListener('resize', () => {
    if (document.getElementById('tab-lessons').classList.contains('active')) {
      clearTimeout(lessonsResizeTimer);
      lessonsResizeTimer = setTimeout(renderLessons, 100);
    }
    if (document.getElementById('tab-marks').classList.contains('active') && document.getElementById('marks-sub-subjects').classList.contains('active')) {
      renderMarksDynamicsChart();
    }
  });
  document.getElementById('btn-cmd-palette').onclick = () => {
    if (document.getElementById('view-main').classList.contains('active')) openCmdPalette();
  };
  document.getElementById('cmd-input').oninput = (e) => renderCmdResults(e.target.value);
  document.getElementById('cmd-palette').onclick = (e) => { if (e.target.id === 'cmd-palette') closeCmdPalette(); };
  window.addEventListener('keydown', (e) => {
    const isMain = document.getElementById('view-main').classList.contains('active');
    const ae = document.activeElement;
    const isTyping = Boolean(ae && (['INPUT', 'TEXTAREA', 'SELECT'].includes(ae.tagName) || ae.isContentEditable));

    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
      if (!isMain) return;
      e.preventDefault();
      openCmdPalette();
      return;
    }
    if (e.key === 'Escape') {
      closeCmdPalette();
      document.getElementById('detail-modal').classList.add('hidden');
      document.getElementById('solar-drawer').classList.add('hidden');
      return;
    }
    if (isTyping || e.ctrlKey || e.altKey || e.metaKey || !isMain) return;

    if (e.key === '?') {
      e.preventDefault();
      openShortcutsModal();
      return;
    }
    const lower = e.key.toLowerCase();
    if (lower === 'r') {
      e.preventDefault();
      refreshDataInPlace();
      return;
    }
    if (document.getElementById('tab-lessons').classList.contains('active')) {
      if (e.key === '[') { document.getElementById('week-prev').click(); return; }
      if (e.key === ']') { document.getElementById('week-next').click(); return; }
      if (lower === 't') { document.getElementById('week-today').click(); return; }
    }
    if (document.getElementById('tab-focus').classList.contains('active') && e.code === 'Space') {
      e.preventDefault();
      toggleFocusTimer();
      return;
    }
    const map = { '1': 'home', '2': 'lessons', '3': 'homeworks', '4': 'marks', '5': 'focus', '6': 'settings' };
    if (map[e.key]) switchTab(map[e.key]);
  });

  (async function init() {
    const savedCfg = await window.myschool.readStore('config');
    if (savedCfg) cfg = mergeConfig(DEFAULT_CFG, savedCfg);
    await window.myschool.setProxy(cfg.network);
    const savedNotes = await window.myschool.readStore('notes');
    if (savedNotes) notesMap = savedNotes;
    const savedBells = await window.myschool.readStore('bells');
    if (Array.isArray(savedBells) && savedBells.length) bells = savedBells;
    const savedFocus = await window.myschool.readStore('focus_stats');
    focusStats = normalizeFocusStats(savedFocus);
    renderFocusStats();

    applyClasses();
    startWeatherLoop();
    updateClocks();

    const getMainLumMood = () => {
      if (Date.now() < mascotDizzyUntil) return 'DIZZY';
      return focusRunning ? 'FOCUSED' : 'IDLE';
    };
    window.MascotLum.mountLum(document.getElementById('login-mascot'), () => 'IDLE');
    window.MascotLum.mountLum(document.getElementById('loading-mascot'), () => 'FOCUSED');
    window.MascotLum.mountLum(document.getElementById('focus-mascot'), getMainLumMood);
    const sidebarLum = window.MascotLum.mountLum(document.getElementById('sidebar-lum'), getMainLumMood, (q, taps) => {
      document.getElementById('sidebar-lum-quip').textContent = q;
      if (taps % 5 === 0) {
        mascotDizzyUntil = Date.now() + 3000;
        if (sidebarLum) sidebarLum.refresh();
        setTimeout(() => { if (sidebarLum) sidebarLum.refresh(); }, 3100);
      }
    });

    const savedAuth = await window.myschool.readStore('auth');
    if (savedAuth && savedAuth.token) enterApp(savedAuth);
    else showView('view-login');
  })();
})();
