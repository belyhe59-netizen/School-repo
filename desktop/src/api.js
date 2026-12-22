(function () {
  const TEST_KEYWORDS_RE = /(контрольн|проверочн|самостоятельн|диктант|зач[её]т|тест(?:ирован|\b)|лабораторн|сочинен|изложен|мцко\b|диагностик|впр\b|огэ\b|егэ\b|экзамен|итогов(?:ая|ый|ое)\s+работ|срез\s+знаний)/i;

  function isoDay(d) {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }

  function shiftDays(base, delta) {
    return new Date(base.getTime() + delta * 86400000);
  }

  function parseNumericMark(val) {
    const n = Number(String(val == null ? '' : val).replace(',', '.'));
    return Number.isFinite(n) && n > 0 ? n : null;
  }

  function weightedAvg(marks) {
    let sum = 0;
    let wSum = 0;
    for (const m of (marks || [])) {
      const v = parseNumericMark(m.value);
      if (v == null) continue;
      const w = Math.max(1, Number(m.weight) || 1);
      sum += v * w;
      wSum += w;
    }
    return wSum > 0 ? sum / wSum : 0;
  }

  function buildDemoData() {
    const today = new Date();
    const lessons = [];
    const dow = (today.getDay() + 6) % 7;
    const monday = shiftDays(today, -dow);

    const templates = [
      [
        { subj: 'Алгебра', s: '08:30', f: '09:15', room: '304', teacher: 'Иванова Е.В.', theme: 'Квадратные неравенства и метод интервалов', mark: '5', hw: 'Номера 412, 415', isControl: false },
        { subj: 'Русский язык', s: '09:25', f: '10:10', room: '211', teacher: 'Смирнова О.А.', theme: 'Сложноподчинённые предложения', mark: null, hw: 'Упражнение 88', isControl: false },
        { subj: 'Физика', s: '10:30', f: '11:15', room: '402', teacher: 'Петров А.С.', theme: 'Контрольная работа: Законы постоянного тока', mark: '5', hw: 'Параграф 19, задачи 1-3', isControl: true, controlLabel: 'Контрольная работа' },
        { subj: 'История', s: '11:35', f: '12:20', room: '115', teacher: 'Козлова Н.И.', theme: 'Реформы второй половины XIX века', mark: '4', hw: 'Конспект главы 6', isControl: false },
        { subj: 'Информатика', s: '12:30', f: '13:15', room: '205', teacher: 'Волков Д.М.', theme: 'Алгоритмы поиска в ширину на графах', mark: null, hw: 'Решить 2 задачи на графы', isControl: false }
      ],
      [
        { subj: 'Геометрия', s: '08:30', f: '09:15', room: '304', teacher: 'Иванова Е.В.', theme: 'Теорема косинусов и решение треугольников', mark: null, hw: 'Теорема косинусов, № 1025', isControl: false },
        { subj: 'Английский язык', s: '09:25', f: '10:10', room: '108', teacher: 'Белова М.К.', theme: 'Проверочная работа: Conditionals & Essay', mark: '5', hw: 'Essay: Space exploration', isControl: true, controlLabel: 'Проверочная работа' },
        { subj: 'Литература', s: '10:30', f: '11:15', room: '211', teacher: 'Смирнова О.А.', theme: 'Композиция и лирические отступления', mark: null, hw: 'Прочитать главы 3-4', isControl: false },
        { subj: 'Химия', s: '11:35', f: '12:20', room: '318', teacher: 'Соколов И.П.', theme: 'Окислительно-восстановительные реакции', mark: '4', hw: 'Уравнения реакций', isControl: false }
      ]
    ];

    const subjectIds = {
      'Алгебра': 1,
      'Русский язык': 2,
      'Физика': 3,
      'История': 4,
      'Информатика': 5,
      'Английский язык': 6,
      'Геометрия': 7,
      'Литература': 8,
      'Химия': 9
    };

    for (let d = 0; d < 12; d++) {
      // Two weeks: Mon-Fri this week (0..4) + Mon-Fri next week (7..11)
      if (d === 5 || d === 6) continue;
      const dateObj = shiftDays(monday, d);
      const dayKey = isoDay(dateObj);
      const list = templates[d % templates.length];
      list.forEach((item, idx) => {
        const isNextWeekControl = d === 8 && idx === 0;
        const isLateWeekTest = d === 4 && idx === 2;
        const isControl = Boolean(item.isControl || isNextWeekControl || isLateWeekTest);
        const controlLabel = isNextWeekControl
          ? 'Итоговая контрольная работа'
          : (isLateWeekTest ? 'Лабораторная работа' : (item.controlLabel || (isControl ? 'Контрольная работа' : '')));
        lessons.push({
          id: (d + 1) * 100 + idx,
          subjectId: subjectIds[item.subj] || (10 + idx),
          subjectName: item.subj,
          start: `${dayKey}T${item.s}:00`,
          finish: `${dayKey}T${item.f}:00`,
          room: item.room,
          teacher: item.teacher,
          lessonTheme: isNextWeekControl ? 'Итоговая контрольная работа по теме «Неравенства»' : item.theme,
          mark: d === dow ? item.mark : null,
          hw: item.hw,
          isControl,
          controlLabel,
          isMissed: d === 0 && idx === 4,
          cancelled: false,
          replaced: d === dow && idx === 3
        });
      });
    }

    const todayStr = isoDay(today);
    const yesterdayStr = isoDay(shiftDays(today, -1));
    const tomorrowStr = isoDay(shiftDays(today, 1));
    const in3DaysStr = isoDay(shiftDays(today, 3));
    const in5DaysStr = isoDay(shiftDays(today, 5));

    const homeworks = [
      { id: 201, subjectName: 'Алгебра', homework: 'Номера 412, 415 — подготовка к контрольной работе', date: todayStr, isDone: false },
      { id: 202, subjectName: 'Русский язык', homework: 'Упражнение 88, синтаксический разбор', date: todayStr, isDone: true },
      { id: 203, subjectName: 'Физика', homework: 'Параграф 19, задачи 1-3 на закон Ома', date: yesterdayStr, isDone: false },
      { id: 204, subjectName: 'История', homework: 'Конспект главы 6 и подготовка к проверочной работе', date: tomorrowStr, isDone: false },
      { id: 205, subjectName: 'Информатика', homework: 'Решить 2 задачи на обход графа (BFS)', date: tomorrowStr, isDone: false },
      { id: 206, subjectName: 'Английский язык', homework: 'Написать эссе 180 слов', date: todayStr, isDone: true },
      { id: 207, subjectName: 'Химия', homework: 'Повторить таблицу растворимости к самостоятельной работе', date: in3DaysStr, isDone: false },
      { id: 208, subjectName: 'Геометрия', homework: 'Зачёт по теореме синусов и косинусов', date: in5DaysStr, isDone: false }
    ];

    const marks = [
      { id: 301, subjectId: 1, subjectName: 'Алгебра', value: '5', weight: 2, date: todayStr, comment: 'Контрольная работа' },
      { id: 302, subjectId: 3, subjectName: 'Физика', value: '5', weight: 3, date: isoDay(shiftDays(today, -1)), comment: 'Лабораторная работа' },
      { id: 303, subjectId: 4, subjectName: 'История', value: '4', weight: 1, date: isoDay(shiftDays(today, -2)), comment: 'Устный ответ' },
      { id: 304, subjectId: 6, subjectName: 'Английский язык', value: '5', weight: 1, date: isoDay(shiftDays(today, -3)), comment: 'Эссе' },
      { id: 305, subjectId: 1, subjectName: 'Алгебра', value: '4', weight: 2, date: isoDay(shiftDays(today, -5)), comment: 'Самостоятельная работа' },
      { id: 306, subjectId: 2, subjectName: 'Русский язык', value: '5', weight: 2, date: isoDay(shiftDays(today, -6)), comment: 'Диктант' },
      { id: 307, subjectId: 3, subjectName: 'Физика', value: '4', weight: 2, date: isoDay(shiftDays(today, -8)), comment: 'Решение задач' },
      { id: 308, subjectId: 4, subjectName: 'История', value: '3', weight: 1, date: isoDay(shiftDays(today, -14)), comment: 'Тест по датам' },
      { id: 309, subjectId: 5, subjectName: 'Информатика', value: '5', weight: 2, date: isoDay(shiftDays(today, -11)), comment: 'Практическая работа' },
      { id: 310, subjectId: 1, subjectName: 'Алгебра', value: '5', weight: 1, date: isoDay(shiftDays(today, -9)), comment: 'Работа у доски' },
      { id: 311, subjectId: 2, subjectName: 'Русский язык', value: '5', weight: 1, date: isoDay(shiftDays(today, -12)), comment: 'Упражнение' },
      { id: 312, subjectId: 6, subjectName: 'Английский язык', value: '4', weight: 1, date: isoDay(shiftDays(today, -18)), comment: 'Аудирование' }
    ];

    const subjectMarks = [
      {
        subjectId: 1,
        subjectName: 'Алгебра',
        avg: 4.60,
        dynamic: 'UP',
        yearMark: '5',
        marks: [
          { value: 5, weight: 1, date: isoDay(shiftDays(today, -14)) },
          { value: 4, weight: 2, date: isoDay(shiftDays(today, -5)) },
          { value: 5, weight: 2, date: todayStr }
        ],
        periods: [
          { title: '1 четверть', avg: 4.40, fixedValue: '4', isCurrent: false },
          { title: '2 четверть', avg: 4.60, fixedValue: null, isCurrent: true }
        ]
      },
      {
        subjectId: 2,
        subjectName: 'Русский язык',
        avg: 5.00,
        dynamic: 'STABLE',
        yearMark: '5',
        marks: [
          { value: 5, weight: 1, date: isoDay(shiftDays(today, -16)) },
          { value: 5, weight: 2, date: isoDay(shiftDays(today, -6)) }
        ],
        periods: [
          { title: '1 четверть', avg: 4.85, fixedValue: '5', isCurrent: false },
          { title: '2 четверть', avg: 5.00, fixedValue: null, isCurrent: true }
        ]
      },
      {
        subjectId: 3,
        subjectName: 'Физика',
        avg: 4.60,
        dynamic: 'UP',
        yearMark: '5',
        marks: [
          { value: 4, weight: 2, date: isoDay(shiftDays(today, -8)) },
          { value: 5, weight: 3, date: isoDay(shiftDays(today, -1)) }
        ],
        periods: [
          { title: '1 четверть', avg: 4.35, fixedValue: '4', isCurrent: false },
          { title: '2 четверть', avg: 4.60, fixedValue: null, isCurrent: true }
        ]
      },
      {
        subjectId: 4,
        subjectName: 'История',
        avg: 3.50,
        dynamic: 'DOWN',
        yearMark: '4',
        marks: [
          { value: 3, weight: 1, date: isoDay(shiftDays(today, -10)) },
          { value: 4, weight: 1, date: isoDay(shiftDays(today, -2)) }
        ],
        periods: [
          { title: '1 четверть', avg: 4.10, fixedValue: '4', isCurrent: false },
          { title: '2 четверть', avg: 3.50, fixedValue: null, isCurrent: true }
        ]
      },
      {
        subjectId: 5,
        subjectName: 'Информатика',
        avg: 5.00,
        dynamic: 'STABLE',
        yearMark: '5',
        marks: [
          { value: 5, weight: 2, date: isoDay(shiftDays(today, -12)) }
        ],
        periods: [
          { title: '1 четверть', avg: 5.00, fixedValue: '5', isCurrent: false },
          { title: '2 четверть', avg: 5.00, fixedValue: null, isCurrent: true }
        ]
      },
      {
        subjectId: 6,
        subjectName: 'Английский язык',
        avg: 5.00,
        dynamic: 'UP',
        yearMark: '5',
        marks: [
          { value: 5, weight: 2, date: isoDay(shiftDays(today, -18)) },
          { value: 5, weight: 1, date: isoDay(shiftDays(today, -3)) }
        ],
        periods: [
          { title: '1 четверть', avg: 4.75, fixedValue: '5', isCurrent: false },
          { title: '2 четверть', avg: 5.00, fixedValue: null, isCurrent: true }
        ]
      }
    ];

    const visits = [
      { date: todayStr, inTime: '08:16', outTime: '13:24', duration: '5 ч 08 м', building: 'Главный корпус', isWarning: false, note: 'Вовремя' },
      { date: yesterdayStr, inTime: '08:34', outTime: '14:15', duration: '5 ч 41 м', building: 'Главный корпус', isWarning: true, note: 'Опоздание 4 мин' },
      { date: isoDay(shiftDays(today, -2)), inTime: '08:19', outTime: '13:20', duration: '5 ч 01 м', building: 'Главный корпус', isWarning: false, note: 'Вовремя' },
      { date: isoDay(shiftDays(today, -3)), inTime: '08:12', outTime: '14:12', duration: '6 ч 00 м', building: 'Главный корпус', isWarning: false, note: 'Вовремя' },
      { date: isoDay(shiftDays(today, -4)), inTime: '08:22', outTime: '13:18', duration: '4 ч 56 м', building: 'Корпус 2', isWarning: false, note: 'Вовремя' }
    ];

    const futureHoliday = shiftDays(today, 18);
    return {
      profile: { name: 'Демо-ученик', className: '9А', school: 'Лицей (Демо-режим)' },
      lessons,
      homeworks,
      marks,
      subjectMarks,
      visits,
      ranking: { place: 3, total: 28, avg: 4.68 },
      mealBalance: { balanceRub: 640 },
      loadedRange: { from: isoDay(monday), to: isoDay(shiftDays(monday, 13)) },
      holidays: [{ title: 'Зимние каникулы', date: isoDay(futureHoliday) }]
    };
  }

  function extractUpcomingTests(lessons, homeworks, refDate) {
    const todayKey = isoDay(refDate || new Date());
    const seen = new Map();

    const addItem = (item) => {
      if (!item.date || item.date < todayKey) return;
      const key = `${item.date}::${String(item.subjectName || '').toLowerCase()}`;
      if (!seen.has(key) || (item.source === 'lesson' && seen.get(key).source !== 'lesson')) {
        seen.set(key, item);
      }
    };

    for (const l of (lessons || [])) {
      const date = String(l.start || '').slice(0, 10);
      if (!date || date < todayKey) continue;
      const theme = String(l.lessonTheme || '');
      const hw = String(l.hw || '');
      const ctrl = String(l.controlLabel || '');
      const isMatch = Boolean(l.isControl) || TEST_KEYWORDS_RE.test(ctrl) || TEST_KEYWORDS_RE.test(theme) || TEST_KEYWORDS_RE.test(hw);
      if (!isMatch) continue;
      const matchedText = ctrl || (TEST_KEYWORDS_RE.test(theme) ? theme : hw) || 'Контрольная работа';
      addItem({
        date,
        subjectName: l.subjectName || 'Предмет',
        title: matchedText.slice(0, 72),
        time: String(l.start || '').slice(11, 16),
        source: 'lesson'
      });
    }

    for (const h of (homeworks || [])) {
      if (h.isDone) continue;
      const date = String(h.date || '').slice(0, 10);
      if (!date || date < todayKey) continue;
      const text = String(h.homework || '');
      if (!TEST_KEYWORDS_RE.test(text)) continue;
      addItem({
        date,
        subjectName: h.subjectName || 'Предмет',
        title: text.slice(0, 72),
        time: '',
        source: 'homework'
      });
    }

    const todayUtc = Date.parse(`${todayKey}T00:00:00Z`);
    const out = Array.from(seen.values()).map((it) => {
      const targetUtc = Date.parse(`${it.date}T00:00:00Z`);
      const daysUntil = Number.isFinite(targetUtc) && Number.isFinite(todayUtc)
        ? Math.max(0, Math.round((targetUtc - todayUtc) / 86400000))
        : 0;
      return Object.assign({}, it, { daysUntil });
    });

    out.sort((a, b) => a.date.localeCompare(b.date) || a.time.localeCompare(b.time));
    return out;
  }

  function escapeIcsText(str) {
    return String(str == null ? '' : str)
      .replace(/\\/g, '\\\\')
      .replace(/\r?\n/g, '\\n')
      .replace(/,/g, '\\,')
      .replace(/;/g, '\\;');
  }

  function toIcsLocalStamp(isoStr) {
    const s = String(isoStr || '').trim();
    if (!s) return null;
    if (/(Z|[+-]\d{2}:?\d{2})$/.test(s)) {
      const d = new Date(s);
      if (!Number.isNaN(d.getTime())) {
        const pad = (n) => String(n).padStart(2, '0');
        return `${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}T${pad(d.getHours())}${pad(d.getMinutes())}00`;
      }
    }
    const m = s.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?/);
    if (!m) return null;
    return `${m[1]}${m[2]}${m[3]}T${m[4]}${m[5]}${m[6] || '00'}`;
  }

  function buildWeekIcs(lessons, anchorDate) {
    const ref = anchorDate instanceof Date && !Number.isNaN(anchorDate.getTime()) ? anchorDate : new Date();
    const dow = (ref.getDay() + 6) % 7;
    const monday = shiftDays(ref, -dow);
    const sunday = shiftDays(monday, 6);
    const startKey = isoDay(monday);
    const endKey = isoDay(sunday);

    const now = new Date();
    const pad = (n) => String(n).padStart(2, '0');
    const dtStamp = `${now.getUTCFullYear()}${pad(now.getUTCMonth() + 1)}${pad(now.getUTCDate())}T${pad(now.getUTCHours())}${pad(now.getUTCMinutes())}${pad(now.getUTCSeconds())}Z`;

    const weekLessons = (lessons || []).filter((l) => {
      const dk = String(l.start || '').slice(0, 10);
      return dk >= startKey && dk <= endKey;
    }).sort((a, b) => String(a.start || '').localeCompare(String(b.start || '')));

    const lines = [
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//MySchool Clean//Desktop 9.0.0//RU',
      'CALSCALE:GREGORIAN',
      'METHOD:PUBLISH',
      `X-WR-CALNAME:MySchool Clean ${startKey}`
    ];

    weekLessons.forEach((l, idx) => {
      const dtStart = toIcsLocalStamp(l.start);
      const dtEnd = toIcsLocalStamp(l.finish) || dtStart;
      if (!dtStart) return;
      const descParts = [];
      if (l.lessonTheme) descParts.push(`Тема: ${l.lessonTheme}`);
      if (l.hw) descParts.push(`ДЗ: ${l.hw}`);
      if (l.teacher) descParts.push(`Преподаватель: ${l.teacher}`);
      lines.push('BEGIN:VEVENT');
      lines.push(`UID:myschool-${l.id || idx}-${dtStart}@myschool.clean`);
      lines.push(`DTSTAMP:${dtStamp}`);
      lines.push(`DTSTART:${dtStart}`);
      lines.push(`DTEND:${dtEnd}`);
      lines.push(`SUMMARY:${escapeIcsText(l.subjectName || 'Урок')}`);
      if (l.room) lines.push(`LOCATION:${escapeIcsText(`Кабинет ${l.room}`)}`);
      if (descParts.length) lines.push(`DESCRIPTION:${escapeIcsText(descParts.join('\n'))}`);
      lines.push('END:VEVENT');
    });

    lines.push('END:VCALENDAR');
    return {
      filename: `myschool-week-${startKey}.ics`,
      count: weekLessons.length,
      startKey,
      endKey,
      content: lines.join('\r\n') + '\r\n'
    };
  }

  let refreshInFlight = null;

  async function refreshAuthSingleFlight(sessionAuth) {
    if (!window.myschool.refreshAuth) return null;
    if (refreshInFlight) return refreshInFlight;
    refreshInFlight = (async () => {
      try {
        const ref = await window.myschool.refreshAuth(sessionAuth);
        if (ref && ref.ok && ref.token) {
          sessionAuth.token = ref.token;
          if (ref.refreshToken) sessionAuth.refreshToken = ref.refreshToken;
          await window.myschool.writeStore('auth', sessionAuth);
          return ref;
        }
        return null;
      } finally {
        refreshInFlight = null;
      }
    })();
    return refreshInFlight;
  }

  function normalizePeriodMarks(rawMarks) {
    return (rawMarks || [])
      .map((m) => ({
        value: parseNumericMark(m.value),
        weight: Math.max(1, Number(m.weight || 1)),
        date: String(m.date || m.lesson_date || '').slice(0, 10),
        comment: m.control_form_name || m.comment || ''
      }))
      .filter((x) => x.value != null);
  }

  function normalizeSubjectMarksPayload(rawList) {
    if (!Array.isArray(rawList)) return null;
    const todayStr = isoDay(new Date());
    return rawList.map((s) => {
      const periodsRaw = Array.isArray(s.periods) ? s.periods : [];
      const periods = periodsRaw.map((p) => {
        const startIso = String(p.start_iso || '').slice(0, 10);
        const endIso = String(p.end_iso || '').slice(0, 10);
        const isCurrent = Boolean(startIso && endIso && startIso <= todayStr && endIso >= todayStr);
        const pMarks = normalizePeriodMarks(p.marks);
        const rawVal = p.value != null ? Number(String(p.value).replace(',', '.')) : NaN;
        const avg = Number.isFinite(rawVal) && rawVal > 0 ? rawVal : weightedAvg(pMarks);
        return {
          title: p.title || 'Период',
          startIso,
          endIso,
          avg: Number.isFinite(avg) ? avg : 0,
          fixedValue: p.fixed_value ? String(p.fixed_value) : null,
          dynamic: p.dynamic || '',
          marks: pMarks,
          isCurrent
        };
      });

      const currentPeriod = periods.find((p) => p.isCurrent)
        || periods.slice().reverse().find((p) => p.marks.length > 0 || p.avg > 0)
        || null;

      const cp = s.current_period || {};
      const mList = currentPeriod && currentPeriod.marks.length
        ? currentPeriod.marks
        : normalizePeriodMarks(s.marks || cp.marks || []);

      const rawAvg = currentPeriod && currentPeriod.avg > 0
        ? currentPeriod.avg
        : (s.average !== undefined && s.average !== null ? s.average : cp.value);
      const parsedAvg = Number(String(rawAvg || 0).replace(',', '.'));
      const finalAvg = Number.isFinite(parsedAvg) && parsedAvg > 0 ? parsedAvg : weightedAvg(mList);

      return {
        subjectId: s.subject_id || 0,
        subjectName: s.subject_name || 'Предмет',
        avg: Number.isFinite(finalAvg) ? finalAvg : 0,
        dynamic: String(s.dynamic || (currentPeriod && currentPeriod.dynamic) || '').toUpperCase(),
        yearMark: s.year_mark ? String(s.year_mark) : null,
        marks: mList,
        periods: periods.map((p) => ({
          title: p.title,
          avg: p.avg,
          fixedValue: p.fixedValue,
          isCurrent: p.isCurrent
        }))
      };
    });
  }

  async function fetchLiveData(sessionAuth, prevCache) {
    const isMosreg = sessionAuth.diary === 'mosreg';
    const apiBase = isMosreg ? 'https://authedu.mosreg.ru/api/' : 'https://school.mos.ru/api/';
    const secBase = isMosreg ? 'https://authedu.mosreg.ru/' : 'https://school.mos.ru/';
    const dnevnikBase = isMosreg ? 'https://myschool.mosreg.ru/' : 'https://dnevnik.mos.ru/';

    const makeHeaders = (tok) => ({
      'Authorization': `Bearer ${tok}`,
      'auth-token': tok,
      'X-Mes-Subsystem': 'familymp',
      'Client-Type': 'diary-mobile',
      'Accept': 'application/json'
    });

    // Activate token on ACL endpoint before family/mobile/v1 calls
    await window.myschool.apiRequest({
      url: `${dnevnikBase}acl/api/users/profile_info`,
      headers: {
        'auth-token': sessionAuth.token,
        'partner-source-id': 'MOBILE',
        'Accept': 'application/json'
      }
    }).catch(() => {});

    let headers = makeHeaders(sessionAuth.token);
    let profRes = await window.myschool.apiRequest({
      url: `${apiBase}family/mobile/v1/profile`,
      headers
    });

    if ((profRes.status === 401 || profRes.status === 403) && window.myschool.refreshAuth) {
      const ref = await refreshAuthSingleFlight(sessionAuth);
      if (ref && ref.ok && ref.token) {
        await window.myschool.apiRequest({
          url: `${dnevnikBase}acl/api/users/profile_info`,
          headers: {
            'auth-token': sessionAuth.token,
            'partner-source-id': 'MOBILE',
            'Accept': 'application/json'
          }
        }).catch(() => {});
        headers = makeHeaders(sessionAuth.token);
        profRes = await window.myschool.apiRequest({
          url: `${apiBase}family/mobile/v1/profile`,
          headers
        });
      }
    }

    if (!profRes.ok || !profRes.json) {
      throw new Error(`HTTP ${profRes.status || 'ERR'}`);
    }
    const child = (profRes.json.children && profRes.json.children[0]) || {};
    const studentId = child.studentId || child.id;
    const personId = child.contingent_guid || child.contingentGuid || child.person_id || child.personId || String(studentId);
    const profileId = (profRes.json.profile && profRes.json.profile.id) || studentId;
    const profType = String((profRes.json.profile && profRes.json.profile.type) || '').toLowerCase();
    const mesRole = (profType.includes('parent') || profType.includes('representative')) ? 'parent' : 'student';

    const now = new Date();
    const fromEv = shiftDays(now, -14);
    const toEv = shiftDays(now, 21);
    const fromMarks = shiftDays(now, -45);
    const fromVisits = shiftDays(now, -30);

    const reqs = [
      window.myschool.apiRequest({
        url: `${secBase}api/eventcalendar/v1/api/events?person_ids=${encodeURIComponent(personId)}&begin_date=${isoDay(fromEv)}&end_date=${isoDay(toEv)}&expand=homework,marks`,
        headers: Object.assign({}, headers, { 'X-Mes-Role': mesRole })
      }),
      window.myschool.apiRequest({
        url: `${apiBase}family/mobile/v1/homeworks?student_id=${studentId}&from=${isoDay(fromEv)}&to=${isoDay(toEv)}`,
        headers
      }),
      window.myschool.apiRequest({
        url: `${apiBase}family/mobile/v1/marks?student_id=${studentId}&from=${isoDay(fromMarks)}&to=${isoDay(now)}`,
        headers
      }),
      window.myschool.apiRequest({
        url: `${apiBase}family/mobile/v1/subject_marks?student_id=${studentId}`,
        headers
      }),
      window.myschool.apiRequest({
        url: `${apiBase}family/mobile/v1/periods_schedules?student_id=${studentId}&from=${isoDay(now)}&to=${isoDay(shiftDays(now, 90))}`,
        headers: Object.assign({}, headers, { 'profile-id': String(profileId) })
      })
    ];

    const [evRes, hwRes, mkRes, subjFullRes, perRes] = await Promise.all(reqs);

    let subjRes = subjFullRes;
    if (!subjRes || !subjRes.ok || !subjRes.json) {
      subjRes = await window.myschool.apiRequest({
        url: `${apiBase}family/mobile/v1/subject_marks/short?student_id=${studentId}`,
        headers
      }).catch(() => ({ ok: false }));
    }

    // Best-effort Visits / Meal Balance / Class Ranking (never breaks main sync)
    let visits = null;
    let mealBalance = null;
    let ranking = null;
    try {
      let contractId = (profRes.json.profile && profRes.json.profile.contract_id)
        || child.contract_id
        || null;
      if (!isMosreg) {
        const mealRes = await window.myschool.apiRequest({
          url: `${apiBase}meals/v2/clients?personId=${encodeURIComponent(personId)}`,
          headers
        });
        if (mealRes && mealRes.ok && mealRes.json) {
          const cidObj = mealRes.json.clientId || mealRes.json.client_id || {};
          if (!contractId) contractId = cidObj.contractId || cidObj.contract_id || null;
          if (typeof mealRes.json.balance === 'number') {
            mealBalance = { balanceRub: Math.round(mealRes.json.balance / 100) };
          }
        }
      }
      if (contractId) {
        const vRes = await window.myschool.apiRequest({
          url: `${apiBase}family/mobile/v1/visits?contract_id=${encodeURIComponent(contractId)}&from=${isoDay(fromVisits)}&to=${isoDay(now)}`,
          headers
        });
        if (vRes && vRes.ok && vRes.json && Array.isArray(vRes.json.payload)) {
          const flat = [];
          for (const dayEntry of vRes.json.payload) {
            const dStr = String(dayEntry.date || '').slice(0, 10);
            const list = Array.isArray(dayEntry.visits) ? dayEntry.visits : [];
            for (const v of list) {
              flat.push({
                date: dStr,
                inTime: String(v.in || '').slice(0, 5) || '—',
                outTime: String(v.out || '').slice(0, 5) || '—',
                duration: String(v.duration || '').trim() || '—',
                building: v.short_name || v.address || 'Школа',
                isWarning: Boolean(v.is_warning),
                note: v.is_warning ? 'Внимание' : (v.type || 'Вход/выход')
              });
            }
          }
          flat.sort((a, b) => b.date.localeCompare(a.date));
          visits = flat;
        }
      }
    } catch {}

    try {
      const rankRes = await window.myschool.apiRequest({
        url: `${secBase}api/ej/rating/v1/rank/class?personId=${encodeURIComponent(personId)}&date=${isoDay(now)}`,
        headers
      });
      if (rankRes && rankRes.ok && Array.isArray(rankRes.json) && rankRes.json.length > 0) {
        const me = rankRes.json.find((r) => String(r.personId || r.person_id || '') === String(personId));
        if (me && me.rank && me.rank.rankPlace) {
          ranking = {
            place: Number(me.rank.rankPlace),
            total: rankRes.json.length,
            avg: Number(me.rank.averageMarkFive || 0)
          };
        }
      }
    } catch {}

    const prev = prevCache && prevCache.data ? prevCache.data : {};

    function mapRawEvent(a, i) {
      const hwDescs = (a.homework && Array.isArray(a.homework.descriptions) && a.homework.descriptions.length)
        ? a.homework.descriptions
        : (a.homework && Array.isArray(a.homework.entries)
          ? a.homework.entries.map((e) => e.description || e.homework).filter(Boolean)
          : []);
      const hwText = hwDescs.join('; ');
      const themeText = a.lesson_theme || a.lesson_name || a.description || '';
      const marksList = Array.isArray(a.marks) ? a.marks : [];
      const controlMark = marksList.find((m) => m && (m.is_exam || Number(m.weight || 1) >= 2 || TEST_KEYWORDS_RE.test(m.control_form_name || '')));
      const hasControlObj = Boolean(a.control && (typeof a.control === 'string' ? a.control.trim() : true));
      const isControl = Boolean(hasControlObj || controlMark || TEST_KEYWORDS_RE.test(themeText) || TEST_KEYWORDS_RE.test(hwText));
      const controlLabel = (controlMark && controlMark.control_form_name)
        || (typeof a.control === 'string' ? a.control : '')
        || (isControl ? 'Контрольная работа' : '');
      return {
        id: a.id || i + 1,
        subjectId: a.subject_id || 0,
        subjectName: a.subject_name || a.title || 'Урок',
        start: a.start_at || a.begin_utc || '',
        finish: a.finish_at || a.end_utc || '',
        room: a.room_number || a.room_name || a.place || '',
        teacher: typeof a.author_name === 'string' ? a.author_name : '',
        lessonTheme: themeText,
        mark: marksList.length ? marksList.map((m) => m.value).filter(Boolean).join(', ') : null,
        hw: hwText,
        isControl,
        controlLabel,
        isMissed: Boolean(a.is_missed_lesson || a.absence_reason_id || a.nonattendance_reason_id),
        cancelled: Boolean(a.cancelled),
        replaced: Boolean(a.replaced)
      };
    }

    const rawEvents = evRes.ok ? ((evRes.json && (evRes.json.response || evRes.json.events || evRes.json)) || []) : null;
    const lessons = Array.isArray(rawEvents)
      ? rawEvents.map(mapRawEvent)
      : (prev.lessons || []);

    const homeworks = (hwRes.ok && hwRes.json && Array.isArray(hwRes.json.payload))
      ? hwRes.json.payload.map((h) => ({
          id: h.homework_entry_student_id || h.homework_entry_id || Math.random(),
          subjectName: h.subject_name || 'Предмет',
          homework: h.homework || '',
          date: h.date || isoDay(now),
          isDone: Boolean(h.is_done)
        }))
      : (prev.homeworks || []);

    const marks = (mkRes.ok && mkRes.json && Array.isArray(mkRes.json.payload))
      ? mkRes.json.payload.map((m) => ({
          id: m.id || Math.random(),
          subjectId: m.subject_id || 0,
          subjectName: m.subject_name || 'Предмет',
          value: String(m.value || ''),
          weight: Math.max(1, Number(m.weight || 1)),
          date: String(m.date || m.lesson_date || isoDay(now)).slice(0, 10),
          comment: [m.control_form_name, m.comment].filter(Boolean).join(' · ')
        }))
      : (prev.marks || []);

    const subjRaw = subjRes && subjRes.ok
      ? (Array.isArray(subjRes.json) ? subjRes.json : (subjRes.json && subjRes.json.payload) || [])
      : null;
    const subjectMarks = normalizeSubjectMarksPayload(subjRaw) || (prev.subjectMarks || []);

    const holidays = (perRes.ok && Array.isArray(perRes.json))
      ? perRes.json.filter((p) => p.type === 'HOLIDAY' || (p.title && p.title.toLowerCase().includes('каникул'))).map((p) => ({
          title: p.title || 'Каникулы',
          date: (p.begin_date || p.date || '').slice(0, 10)
        }))
      : (prev.holidays || []);

    return {
      profile: {
        name: [child.last_name, child.first_name].filter(Boolean).join(' ') || 'Ученик',
        className: child.class_name || '',
        classLevelId: Number(child.class_level_id) || 0,
        school: (child.school && child.school.short_name) || '',
        personId,
        mesRole
      },
      lessons,
      homeworks,
      marks,
      subjectMarks,
      visits: visits !== null ? visits : (prev.visits || []),
      ranking: ranking !== null ? ranking : (prev.ranking || null),
      mealBalance: mealBalance !== null ? mealBalance : (prev.mealBalance || null),
      loadedRange: { from: isoDay(fromEv), to: isoDay(toEv) },
      holidays
    };
  }

  async function fetchWeekEvents(sessionAuth, profile, anchorDate) {
    if (!sessionAuth || sessionAuth.demo || !profile || !profile.personId) return null;
    const isMosreg = sessionAuth.diary === 'mosreg';
    const secBase = isMosreg ? 'https://authedu.mosreg.ru/' : 'https://school.mos.ru/';
    const ref = anchorDate instanceof Date ? anchorDate : new Date();
    const dow = (ref.getDay() + 6) % 7;
    const mon = shiftDays(ref, -dow);
    const sun = shiftDays(mon, 6);
    const res = await window.myschool.apiRequest({
      url: `${secBase}api/eventcalendar/v1/api/events?person_ids=${encodeURIComponent(profile.personId)}&begin_date=${isoDay(mon)}&end_date=${isoDay(sun)}&expand=homework,marks`,
      headers: {
        'Authorization': `Bearer ${sessionAuth.token}`,
        'auth-token': sessionAuth.token,
        'X-Mes-Subsystem': 'familymp',
        'Client-Type': 'diary-mobile',
        'X-Mes-Role': profile.mesRole || 'student',
        'Accept': 'application/json'
      }
    });
    if (!res || !res.ok || !res.json) return null;
    const rawEvents = res.json.response || res.json.events || res.json;
    if (!Array.isArray(rawEvents)) return null;
    return {
      from: isoDay(mon),
      to: isoDay(sun),
      lessons: rawEvents.map((a, i) => {
        const hwDescs = (a.homework && Array.isArray(a.homework.descriptions) && a.homework.descriptions.length)
          ? a.homework.descriptions
          : (a.homework && Array.isArray(a.homework.entries)
            ? a.homework.entries.map((e) => e.description || e.homework).filter(Boolean)
            : []);
        const hwText = hwDescs.join('; ');
        const themeText = a.lesson_theme || a.lesson_name || a.description || '';
        const marksList = Array.isArray(a.marks) ? a.marks : [];
        const controlMark = marksList.find((m) => m && (m.is_exam || Number(m.weight || 1) >= 2 || TEST_KEYWORDS_RE.test(m.control_form_name || '')));
        const hasControlObj = Boolean(a.control && (typeof a.control === 'string' ? a.control.trim() : true));
        const isControl = Boolean(hasControlObj || controlMark || TEST_KEYWORDS_RE.test(themeText) || TEST_KEYWORDS_RE.test(hwText));
        const controlLabel = (controlMark && controlMark.control_form_name)
          || (typeof a.control === 'string' ? a.control : '')
          || (isControl ? 'Контрольная работа' : '');
        return {
          id: a.id || (Date.parse(a.start_at || '') || i + 1),
          subjectId: a.subject_id || 0,
          subjectName: a.subject_name || a.title || 'Урок',
          start: a.start_at || a.begin_utc || '',
          finish: a.finish_at || a.end_utc || '',
          room: a.room_number || a.room_name || a.place || '',
          teacher: typeof a.author_name === 'string' ? a.author_name : '',
          lessonTheme: themeText,
          mark: marksList.length ? marksList.map((m) => m.value).filter(Boolean).join(', ') : null,
          hw: hwText,
          isControl,
          controlLabel,
          isMissed: Boolean(a.is_missed_lesson || a.absence_reason_id || a.nonattendance_reason_id),
          cancelled: Boolean(a.cancelled),
          replaced: Boolean(a.replaced)
        };
      })
    };
  }

  async function toggleHomeworkDone(sessionAuth, homeworkId, makeDone) {
    if (!sessionAuth || sessionAuth.demo) return true;
    if (!Number.isInteger(Number(homeworkId)) || Number(homeworkId) <= 0) return false;
    const isMosreg = sessionAuth.diary === 'mosreg';
    const apiBase = isMosreg ? 'https://authedu.mosreg.ru/api/' : 'https://school.mos.ru/api/';
    const res = await window.myschool.apiRequest({
      url: `${apiBase}family/mobile/v1/homeworks/${homeworkId}/done`,
      method: makeDone ? 'POST' : 'DELETE',
      headers: {
        'Authorization': `Bearer ${sessionAuth.token}`,
        'auth-token': sessionAuth.token,
        'X-Mes-Subsystem': 'familymp',
        'Client-Type': 'diary-mobile'
      }
    });
    return res.ok;
  }

  const GDZ_EXCLUDED_TOKENS = [
    'физкультур', 'физическая культ', 'музык', 'изобразительн',
    'технолог', 'разговоры о важном', 'орксэ', 'основы религиоз',
    'обж', 'основы безопасности', 'хореограф', 'ритмик', 'проектная деятельн'
  ];

  const GDZ_POPULAR_AUTHORS = {
    'Алгебра': ['Макарычев', 'Мерзляк', 'Мордкович', 'Алимов', 'Колягин', 'Никольский'],
    'Геометрия': ['Атанасян', 'Мерзляк', 'Погорелов', 'Бутузов'],
    'Математика': ['Виленкин', 'Мерзляк', 'Никольский', 'Дорофеев', 'Петерсон', 'Моро'],
    'Русский язык': ['Ладыженская', 'Бархударов', 'Разумовская', 'Рыбченкова', 'Тростенцова'],
    'Физика': ['Пёрышкин', 'Лукашик', 'Генденштейн', 'Мякишев', 'Марон'],
    'Химия': ['Габриелян', 'Рудзитис', 'Еремин', 'Кузнецова'],
    'Английский язык': ['Spotlight Ваулина', 'Spotlight Афанасьева', 'Starlight', 'Rainbow', 'Кузовлев'],
    'Информатика': ['Босова', 'Поляков', 'Семакин'],
    'Биология': ['Пасечник', 'Пономарева', 'Сивоглазов'],
    'География': ['Алексеев', 'Климанова', 'Домогацких'],
    'История': ['Мединский', 'Торкунов', 'Арсентьев', 'Вигасин'],
    'Обществознание': ['Боголюбов', 'Котова Лискова'],
    'Литература': ['Коровина', 'Меркин'],
    'Вероятность и статистика': ['Высоцкий Ященко', 'Тюрин', 'Бунимович']
  };

  const GDZ_SUPPLEMENTAL_TOKENS = [
    'рабочая тетрадь', 'тетрадь', 'контрольные', 'самостоятельные',
    'дидактические', 'проверочные', 'тесты', 'тренажер', 'тренажёр',
    'контурные карты', 'атлас', 'методическое пособие'
  ];

  const GDZ_BOOK_PATH_RE = /^\/class-(?:1[01]|[1-9])\/[a-z0-9_-]+\/[a-z0-9_-]+\/$/i;
  const GDZ_CHAPTER_EX_RE = /^\d+-(?:chapter|par|p|part|glava|section)-(\d+)$/i;
  const GDZ_PAGE_COMP_RE = /^\d+-page-(\d+)$/i;
  const gdzBooksCache = new Map();
  const gdzBookHtmlCache = new Map();

  function mapSubjectToGdz(rawSubject) {
    const raw = String(rawSubject || '').trim();
    if (!raw) return null;
    const lower = raw.toLowerCase();
    if (lower === 'изо' || lower === 'труд' || GDZ_EXCLUDED_TOKENS.some((t) => lower.includes(t))) return null;
    if (lower.includes('алгебр')) return { canonical: 'Алгебра', slug: 'algebra' };
    if (lower.includes('геометр')) return { canonical: 'Геометрия', slug: 'geometria' };
    if (lower.includes('вероятност') && lower.includes('статист')) return { canonical: 'Вероятность и статистика', slug: 'matematika' };
    if (lower.includes('математ')) return { canonical: 'Математика', slug: 'matematika' };
    if (lower.includes('русск') && (lower.includes('язык') || lower.includes('родн') || lower === 'русский')) return { canonical: 'Русский язык', slug: 'russkii_yazik' };
    if (lower.includes('литератур')) return { canonical: 'Литература', slug: 'literatura' };
    if (lower.includes('англ')) return { canonical: 'Английский язык', slug: 'english' };
    if (lower.includes('немец')) return { canonical: 'Немецкий язык', slug: 'nemeckiy_yazik' };
    if (lower.includes('француз')) return { canonical: 'Французский язык', slug: 'francuzskiy_yazik' };
    if (lower.includes('испанск')) return { canonical: 'Испанский язык', slug: 'spanish' };
    if (lower.includes('физик')) return { canonical: 'Физика', slug: 'fizika' };
    if (lower.includes('хими')) return { canonical: 'Химия', slug: 'himiya' };
    if (lower.includes('биолог')) return { canonical: 'Биология', slug: 'biologiya' };
    if (lower.includes('географ')) return { canonical: 'География', slug: 'geografiya' };
    if (lower.includes('истори')) return { canonical: 'История', slug: 'istoriya' };
    if (lower.includes('обществозн')) return { canonical: 'Обществознание', slug: 'obshhestvoznanie' };
    if (lower.includes('информат')) return { canonical: 'Информатика', slug: 'informatika' };
    if (lower.includes('окружающ')) return { canonical: 'Окружающий мир', slug: 'okruzhajushhij_mir' };
    if (lower.includes('черчен')) return { canonical: 'Черчение', slug: 'cherchenie' };
    return null;
  }

  function resolveStudentGrade(profile, overrideGrade) {
    const ov = Number(overrideGrade) || 0;
    if (ov >= 1 && ov <= 11) return ov;
    if (!profile) return null;
    const lvl = Number(profile.classLevelId) || 0;
    if (lvl >= 1 && lvl <= 11) return lvl;
    const cn = String(profile.className || '').trim();
    const m = cn.match(/^\s*(\d{1,2})/);
    if (m) {
      const g = Number(m[1]);
      if (g >= 1 && g <= 11) return g;
    }
    return null;
  }

  function expandGdzNumbers(rawGroup) {
    const out = [];
    const parts = String(rawGroup || '').split(/[,;]/);
    for (const part of parts) {
      const clean = part.trim();
      if (!clean) continue;
      const r = clean.split(/[-–—]/);
      if (r.length === 2) {
        const s = Number(r[0].trim());
        const e = Number(r[1].trim());
        if (Number.isInteger(s) && Number.isInteger(e) && s > 0 && e >= s) {
          if (e - s >= 1 && e - s <= 5) {
            for (let n = s; n <= e; n++) out.push(String(n));
          } else {
            out.push(String(s));
            if (e !== s) out.push(String(e));
          }
          continue;
        }
      }
      const single = Number(clean);
      if (Number.isInteger(single) && single > 0) out.push(String(single));
    }
    return out;
  }

  function extractHomeworkTasks(text) {
    const combined = String(text || '').trim();
    if (!combined) return [];
    const ex = new Map();
    const pg = new Map();
    const pr = new Map();
    const exRe = /(?:№+|номер(?:а|ов)?|упр(?:ажнени[еяй])?\.?|зад(?:ач[аи]|ани[еяй])?\.?|ex\.?|task)\s*([0-9]{1,4}(?:\s*[-–—]\s*[0-9]{1,4}|\s*[,;]\s*[0-9]{1,4})*)/gi;
    const pgRe = /(?:стр(?:аниц[аы])?\.?|(?:^|[\s,(])с\.|(?:^|[\s,(])p\.)\s*([0-9]{1,4}(?:\s*[-–—]\s*[0-9]{1,4})?)/gi;
    const prRe = /(?:§+|пар(?:аграф)?\.?|(?:^|[\s,(])п\.)\s*([0-9]{1,3}(?:\s*[-–—]\s*[0-9]{1,3})?)/gi;

    let m;
    while ((m = exRe.exec(combined)) !== null) {
      const isUpr = m[0].trim().toLowerCase().startsWith('упр');
      for (const n of expandGdzNumbers(m[1])) {
        const num = Number(n);
        if (num >= 1900 && num <= 2100) continue;
        if (!ex.has(n)) ex.set(n, { kind: 'EXERCISE', number: n, queryTerm: isUpr ? `упражнение ${n}` : `номер ${n}`, label: isUpr ? `ГДЗ упр. ${n}` : `ГДЗ № ${n}` });
      }
    }
    while ((m = pgRe.exec(combined)) !== null) {
      for (const n of expandGdzNumbers(m[1])) {
        const num = Number(n);
        if (num >= 1900 && num <= 2100) continue;
        if (!pg.has(n)) pg.set(n, { kind: 'PAGE', number: n, queryTerm: `стр ${n}`, label: `ГДЗ стр. ${n}` });
      }
    }
    while ((m = prRe.exec(combined)) !== null) {
      for (const n of expandGdzNumbers(m[1])) {
        const num = Number(n);
        if (num >= 1900 && num <= 2100) continue;
        if (!pr.has(n)) pr.set(n, { kind: 'PARAGRAPH', number: n, queryTerm: `параграф ${n}`, label: `ГДЗ § ${n}` });
      }
    }
    if (ex.size === 0 && pg.size === 0 && pr.size === 0) {
      const bareRe = /\b(\d{1,4})\b/g;
      const unitRe = /^\s*(?:слов|слово|предложен|задач|задани|уравнен|пример|строк|минут|мин\.|час|част|вариант|глав|раз|балл|класс|кл\.|тест|вопрос|абзац|страниц|лет|год|г\.)/i;
      while ((m = bareRe.exec(combined)) !== null) {
        const n = m[1];
        const num = Number(n);
        if (num <= 0 || (num >= 1900 && num <= 2100)) continue;
        const after = combined.slice(m.index + m[0].length);
        if (unitRe.test(after) || /^\s*[./]\s*\d{1,2}/.test(after)) continue;
        const beforeCh = m.index > 0 ? combined[m.index - 1] : '';
        if (beforeCh === '.' || beforeCh === '/') continue;
        if (!ex.has(n)) ex.set(n, { kind: 'EXERCISE', number: n, queryTerm: `номер ${n}`, label: `ГДЗ № ${n}` });
      }
    }
    return [...ex.values(), ...pg.values(), ...pr.values()].slice(0, 8);
  }

  function normalizeGdzBookPath(raw) {
    let clean = String(raw || '').trim()
      .replace(/^https?:\/\/(?:www\.)?gdz\.ru/i, '')
      .split('?')[0]
      .split('#')[0]
      .replace(/^\/+|\/+$/g, '');
    if (!clean) return null;
    const norm = `/${clean}/`;
    return GDZ_BOOK_PATH_RE.test(norm) ? norm : null;
  }

  function normCyrillic(str) {
    return String(str || '').toLowerCase().replace(/ё/g, 'е').trim();
  }

  function parseGdzBooksFromHtml(html, subjectSlug) {
    if (!html || typeof html !== 'string') return [];
    const seen = new Set();
    const out = [];
    const slugNeedle = `/${String(subjectSlug || '').toLowerCase()}/`;
    const tagRe = /<a\b[^>]*>/gi;
    let m;
    while ((m = tagRe.exec(html)) !== null) {
      const tag = m[0];
      const clsMatch = tag.match(/class\s*=\s*"([^"]+)"/i);
      if (!clsMatch || !clsMatch[1].toLowerCase().includes('book__link')) continue;
      const hrefMatch = tag.match(/href\s*=\s*"([^"]+)"/i);
      if (!hrefMatch) continue;
      const bookPath = normalizeGdzBookPath(hrefMatch[1]);
      if (!bookPath || !bookPath.toLowerCase().includes(slugNeedle)) continue;
      if (seen.has(bookPath)) continue;
      seen.add(bookPath);
      const titleMatch = tag.match(/title\s*=\s*"([^"]+)"/i);
      const rawTitle = (titleMatch ? titleMatch[1] : '')
        .replace(/^ГДЗ\s+/i, '')
        .replace(/\s+/g, ' ')
        .trim();
      const title = rawTitle || bookPath.replace(/^\/|\/$/g, '').split('/').pop();
      const lower = `${title} ${bookPath}`.toLowerCase();
      const isSupplemental = GDZ_SUPPLEMENTAL_TOKENS.some((tok) => lower.includes(tok));
      out.push({ path: bookPath, title, isSupplemental });
    }
    return out;
  }

  function pickPreferredGdzBook(books, savedBookPath, savedAuthor) {
    if (!Array.isArray(books) || books.length === 0) return null;
    const normSaved = normalizeGdzBookPath(savedBookPath);
    if (normSaved) {
      const exact = books.find((b) => b.path.toLowerCase() === normSaved.toLowerCase());
      if (exact) return exact;
    }
    const cleanAuthor = String(savedAuthor || '').trim();
    if (cleanAuthor) {
      const tokens = normCyrillic(cleanAuthor).split(/\s+/).filter((t) => t.length >= 3);
      if (tokens.length > 0) {
        const primary = books.find((b) => !b.isSupplemental && tokens.some((t) => normCyrillic(b.title).includes(t) || b.path.toLowerCase().includes(t)));
        if (primary) return primary;
        const anyBook = books.find((b) => tokens.some((t) => normCyrillic(b.title).includes(t) || b.path.toLowerCase().includes(t)));
        if (anyBook) return anyBook;
      }
    }
    return books.find((b) => !b.isSupplemental) || books[0];
  }

  function findBestGdzTaskUrl(bookPath, bookHtml, task) {
    const cleanBookPath = normalizeGdzBookPath(bookPath);
    if (!cleanBookPath || !bookHtml || !task || !task.number) return null;
    const n = String(task.number).trim();
    if (!n) return null;

    const prefixLower = cleanBookPath.toLowerCase();
    const tails = new Set();
    const hrefRe = /href\s*=\s*"([^"]+)"/gi;
    let m;
    while ((m = hrefRe.exec(bookHtml)) !== null) {
      const rawHref = m[1].split('?')[0].split('#')[0];
      if (!rawHref.toLowerCase().startsWith(prefixLower)) continue;
      const rest = rawHref.slice(cleanBookPath.length).replace(/^\/+|\/+$/g, '');
      if (!rest || rest.includes('/')) continue;
      tails.add(rest);
    }
    if (tails.size === 0) return null;

    let bestTail = null;
    let bestScore = Infinity;
    const parRe1 = new RegExp(`^\\d+-${n}-1$`);
    const parRe2 = new RegExp(`^${n}-1$`);

    for (const tail of tails) {
      const lower = tail.toLowerCase();
      let score = null;
      if (task.kind === 'EXERCISE') {
        const ch = lower.match(GDZ_CHAPTER_EX_RE);
        if (lower === `task-${n}` || lower === `${n}-nom` || lower === n) score = 1;
        else if (lower === `${n}-task` || lower === `${n}-item` || lower === `item-${n}` || lower === `upr-${n}` || lower === `${n}-upr` || lower === `nom-${n}` || lower === `z-${n}` || lower === `${n}-z`) score = 2;
        else if (ch && ch[1] === n) score = 3;
        else if (!ch && lower.endsWith(`-${n}`) && !lower.includes('-str') && !lower.includes('-page')) score = 5;
        else if (!ch && lower.startsWith(`${n}-`) && !lower.includes('-chapter-') && !lower.includes('-str') && !lower.includes('-par') && !lower.includes('-page')) score = 6;
      } else if (task.kind === 'PAGE') {
        const pg = lower.match(GDZ_PAGE_COMP_RE);
        if (lower === `${n}-str` || lower === `str-${n}` || lower === `page-${n}` || lower === `${n}-page` || lower === `s-${n}` || lower === `${n}-s`) score = 1;
        else if (pg && pg[1] === n) score = 2;
        else if (lower.includes(`str-${n}`) || lower.includes(`page-${n}`) || lower.includes(`${n}-str`)) score = 4;
      } else if (task.kind === 'PARAGRAPH') {
        if (lower === `${n}-par` || lower === `par-${n}` || lower === `p-${n}` || lower === `${n}-p` || lower === `paragraph-${n}`) score = 1;
        else if (parRe1.test(lower)) score = 2;
        else if (parRe2.test(lower)) score = 3;
      }
      if (score !== null && score < bestScore) {
        bestScore = score;
        bestTail = tail;
        if (bestScore === 1) break;
      }
    }
    return bestTail ? `https://gdz.ru${cleanBookPath}${bestTail}/` : null;
  }

  async function fetchGdzBooks(grade, slug) {
    if (!grade || grade < 1 || grade > 11 || !slug || !window.myschool || !window.myschool.fetchGdzPage) return [];
    const key = `${grade}:${slug}`;
    if (gdzBooksCache.has(key)) return gdzBooksCache.get(key);
    try {
      const res = await window.myschool.fetchGdzPage(`/class-${grade}/${slug}/`);
      if (res && res.ok && res.html) {
        const parsed = parseGdzBooksFromHtml(res.html, slug);
        if (parsed.length > 0) gdzBooksCache.set(key, parsed);
        return parsed;
      }
    } catch {}
    return [];
  }

  async function fetchGdzBookHtml(bookPath) {
    const clean = normalizeGdzBookPath(bookPath);
    if (!clean || !window.myschool || !window.myschool.fetchGdzPage) return null;
    if (gdzBookHtmlCache.has(clean)) return gdzBookHtmlCache.get(clean);
    try {
      const res = await window.myschool.fetchGdzPage(clean);
      if (res && res.ok && res.html) {
        gdzBookHtmlCache.set(clean, res.html);
        return res.html;
      }
    } catch {}
    return null;
  }

  async function resolveDirectGdzUrl(match, task) {
    if (!match) return 'https://gdz.ru/';
    let bookPath = normalizeGdzBookPath(match.savedBookPath);
    if (!bookPath && match.grade) {
      const books = await fetchGdzBooks(match.grade, match.slug);
      const picked = pickPreferredGdzBook(books, match.savedBookPath, match.author);
      if (picked) bookPath = picked.path;
    }
    if (!bookPath) return match.catalogUrl;
    if (task) {
      const html = await fetchGdzBookHtml(bookPath);
      if (html) {
        const exactUrl = findBestGdzTaskUrl(bookPath, html, task);
        if (exactUrl) return exactUrl;
      }
    }
    return `https://gdz.ru${bookPath}`;
  }

  function resolveHomeworkGdz(subjectName, hwText, profile, gdzCfg) {
    const mapped = mapSubjectToGdz(subjectName);
    if (!mapped) return null;
    const grade = resolveStudentGrade(profile, gdzCfg && gdzCfg.gdzGradeOverride);
    const authorsMap = (gdzCfg && gdzCfg.gdzAuthors) || {};
    const booksMap = (gdzCfg && gdzCfg.gdzBooks) || {};
    const titlesMap = (gdzCfg && gdzCfg.gdzBookTitles) || {};
    const author = String(authorsMap[mapped.canonical] || '').trim();
    const savedBookPath = normalizeGdzBookPath(booksMap[mapped.canonical] || '');
    const savedBookTitle = String(titlesMap[mapped.canonical] || '').trim();
    const tasks = extractHomeworkTasks(hwText);
    const catalogUrl = grade ? `https://gdz.ru/class-${grade}/${mapped.slug}/` : 'https://gdz.ru/';
    return {
      canonical: mapped.canonical,
      slug: mapped.slug,
      grade,
      author,
      savedBookPath,
      savedBookTitle,
      tasks,
      catalogUrl,
      popularAuthors: GDZ_POPULAR_AUTHORS[mapped.canonical] || []
    };
  }

  window.MySchoolAPI = {
    isoDay,
    buildDemoData,
    fetchLiveData,
    fetchWeekEvents,
    toggleHomeworkDone,
    extractUpcomingTests,
    buildWeekIcs,
    TEST_KEYWORDS_RE,
    GDZ_POPULAR_AUTHORS,
    resolveHomeworkGdz,
    fetchGdzBooks,
    resolveDirectGdzUrl,
    parseGdzBooksFromHtml,
    pickPreferredGdzBook,
    findBestGdzTaskUrl,
    normalizeGdzBookPath
  };
})();
