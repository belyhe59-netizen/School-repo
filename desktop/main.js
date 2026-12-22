const { app, BrowserWindow, ipcMain, session, Tray, Menu, Notification, nativeImage, screen, net, safeStorage, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const http = require('http');
const tcpNet = require('net');

const IS_SMOKE = process.argv.includes('--smoke-test');
if (IS_SMOKE) {
  app.setPath('userData', fs.mkdtempSync(path.join(os.tmpdir(), 'myschool-smoke-')));
} else {
  const gotLock = app.requestSingleInstanceLock();
  if (!gotLock) {
    app.quit();
  }
}

const MES_AUTH_ISSUER = 'Bearer FqzGn1dTJ9BQCHgV0rmMjtYFIgaFf9TrGVEzgtju-zbtIbeJSkIyDcl0e2QMirTNpEqovTT8NvOLZI0XklVEIw';
const MES_SOFTWARE_STATEMENT = 'eyJ0eXAiOiJKV1QiLCJibGl0ejpraW5kIjoiU09GVF9TVE0iLCJhbGciOiJSUzI1NiJ9.eyJncmFudF90eXBlcyI6WyJhdXRob3JpemF0aW9uX2NvZGUiLCJwYXNzd29yZCIsImNsaWVudF9jcmVkZW50aWFscyIsInJlZnJlc2hfdG9rZW4iXSwic2NvcGUiOiJiaXJ0aGRheSBibGl0el9jaGFuZ2VfcGFzc3dvcmQgYmxpdHpfYXBpX3VzZWNfY2hnIGJsaXR6X3VzZXJfcmlnaHRzIGNvbnRhY3RzIG9wZW5pZCBwcm9maWxlIGJsaXR6X3JtX3JpZ2h0cyBibGl0el9hcGlfc3lzX3VzZXJfY2hnIGJsaXR6X2FwaV9zeXNfdXNlcnMgYmxpdHpfYXBpX3N5c191c2Vyc19jaGcgc25pbHMgYmxpdHpfYXBpX3N5c191c2VjX2NoZyBibGl0el9xcl9hdXRoIiwianRpIjoiYTVlM2NiMGQtYTBmYi00ZjI1LTk3ODctZTllYzRjOTFjM2ZkIiwic29mdHdhcmVfaWQiOiJkbmV2bmlrLm1vcy5ydSIsInNvZnR3YXJlX3ZlcnNpb24iOiIxIiwicmVzcG9uc2VfdHlwZXMiOlsiY29kZSIsInRva2VuIl0sImlhdCI6MTYzNjcyMzQzOSwiaXNzIjoiaHR0cHM6Ly9sb2dpbi5tb3MucnUiLCJyZWRpcmVjdF91cmlzIjpbImh0dHA6Ly9sb2NhbGhvc3QiLCJzaGVsbDovL2F1dGhwb3J0YWwiLCJkbmV2bmlrLW1lczovL29hdXRoMnJlZGlyZWN0IiwiaHR0cHM6Ly9zY2hvb2wubW9zLnJ1L2F1dGgvbWFpbi9jYWxsYmFjayIsImh0dHBzOi8vc2Nob29sLm1vcy5ydS92MS9vYXV0aC9jYWxsYmFjayIsImh0dHBzOi8vZG5ldm5pay5tb3MucnUvc3VkaXIiLCJodHRwczovL3NjaG9vbC5tb3MucnUvYXV0aC9jYWxsYmFjayIsImh0dHA6Ly9kbmV2bmlrLm1vcy5ydS9zdWRpciJdLCJhdWQiOlsiZG5ldm5pay5tb3MucnUiXX0.EERWGw5RGhLQ1vBiGrdG_eJrCyJEyan-H4UWT1gr4B9ZfP58pyJoVw5wTt8YFqzwbvHNQBnvrYfMCzOkHpsU7TxlETJpbWcWbnV5JI-inzXGyKCic2fAVauVCjos3v6AFiP6Uw6ZXIC6b9kQ5WgRVM66B9UwAB2MKTThTohJP7_MNZJ0RiOd8RLlvF4C7yfuqoGU2-KWLwr78ATniTvYFWszl8jAi_SiD9Ai1GWW4mO9-JQ01f4N9umC5Cy2tYiZhxbaz2rOsAQBBjY6rbCCJbCpb1lyGfs2qhhAB-ODGTq7W7r1WBlAm5EXlPpuW_9pi8uxdxiqjkG3d6xy7h7gtQ';

let mainWindow = null;
let tray = null;
let isQuitting = false;

function storePath(name) {
  const safe = String(name || 'store').replace(/[^a-zA-Z0-9_-]/g, '');
  return path.join(app.getPath('userData'), `${safe}.json`);
}

function decryptSecret(val) {
  if (!val || typeof val !== 'string') return val;
  if (val.startsWith('enc:') && safeStorage.isEncryptionAvailable()) {
    try {
      return safeStorage.decryptString(Buffer.from(val.slice(4), 'base64'));
    } catch {
      return '';
    }
  }
  return val;
}

function encryptSecret(val) {
  if (!val || typeof val !== 'string') return val;
  if (safeStorage.isEncryptionAvailable()) {
    try {
      return 'enc:' + safeStorage.encryptString(val).toString('base64');
    } catch {
      return val;
    }
  }
  return val;
}

function readJsonStore(name) {
  try {
    const file = storePath(name);
    if (!fs.existsSync(file)) return null;
    const parsed = JSON.parse(fs.readFileSync(file, 'utf8'));
    if (name === 'auth' && parsed && typeof parsed === 'object') {
      if (parsed.token) parsed.token = decryptSecret(parsed.token);
      if (parsed.refreshToken) parsed.refreshToken = decryptSecret(parsed.refreshToken);
      if (parsed.clientSecret) parsed.clientSecret = decryptSecret(parsed.clientSecret);
    }
    return parsed;
  } catch {
    return null;
  }
}

function writeJsonStore(name, data) {
  try {
    const file = storePath(name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    let toWrite = data;
    if (name === 'auth' && data && typeof data === 'object') {
      toWrite = Object.assign({}, data);
      if (toWrite.token) toWrite.token = encryptSecret(toWrite.token);
      if (toWrite.refreshToken) toWrite.refreshToken = encryptSecret(toWrite.refreshToken);
      if (toWrite.clientSecret) toWrite.clientSecret = encryptSecret(toWrite.clientSecret);
    }
    fs.writeFileSync(file, JSON.stringify(toWrite, null, 2), 'utf8');
    return true;
  } catch {
    return false;
  }
}

function getArgValue(prefix) {
  const hit = process.argv.find((a) => a.startsWith(prefix));
  return hit ? hit.slice(prefix.length) : null;
}

function setupTray() {
  try {
    const iconPath = path.join(__dirname, 'assets', 'icon.png');
    const img = nativeImage.createFromPath(iconPath);
    if (img.isEmpty()) return;
    tray = new Tray(img.resize({ width: 18, height: 18 }));
    tray.setToolTip('MySchool Clean');
    const menu = Menu.buildFromTemplate([
      { label: 'Открыть окно', click: () => { if (mainWindow) { mainWindow.show(); mainWindow.focus(); } } },
      { label: 'Выход', click: () => { isQuitting = true; app.quit(); } }
    ]);
    tray.setContextMenu(menu);
    tray.on('double-click', () => {
      if (mainWindow) { mainWindow.show(); mainWindow.focus(); }
    });
  } catch {}
}

function isVisibleBounds(b) {
  if (!b || typeof b.x !== 'number' || typeof b.y !== 'number') return false;
  const w = Math.max(780, Number(b.width) || 1240);
  const h = Math.max(560, Number(b.height) || 820);
  return screen.getAllDisplays().some((d) => {
    const wa = d.workArea;
    return b.x + w > wa.x + 80 && b.x < wa.x + wa.width - 80 &&
      b.y + h > wa.y + 80 && b.y < wa.y + wa.height - 80;
  });
}

function createWindow() {
  const isSmoke = IS_SMOKE;
  const shotDir = getArgValue('--screenshot-dir=');
  const savedBounds = readJsonStore('window-state') || {};
  const validPos = isVisibleBounds(savedBounds);

  mainWindow = new BrowserWindow({
    width: Math.max(780, Number(savedBounds.width) || 1240),
    height: Math.max(560, Number(savedBounds.height) || 820),
    x: validPos ? savedBounds.x : undefined,
    y: validPos ? savedBounds.y : undefined,
    minWidth: 780,
    minHeight: 560,
    show: isSmoke ? Boolean(shotDir) : true,
    frame: false,
    backgroundColor: '#000000',
    icon: path.join(__dirname, 'assets', 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  mainWindow.webContents.on('will-navigate', (event, navUrl) => {
    if (!navUrl.startsWith('file://')) {
      event.preventDefault();
    }
  });

  if (savedBounds.isMaximized && !isSmoke) {
    mainWindow.maximize();
  }

  let saveBoundsTimer = null;
  const saveBounds = () => {
    if (saveBoundsTimer) clearTimeout(saveBoundsTimer);
    saveBoundsTimer = setTimeout(() => {
      if (!mainWindow || mainWindow.isDestroyed()) return;
      const bounds = mainWindow.getNormalBounds();
      writeJsonStore('window-state', {
        x: bounds.x,
        y: bounds.y,
        width: bounds.width,
        height: bounds.height,
        isMaximized: mainWindow.isMaximized()
      });
    }, 250);
  };
  mainWindow.on('resize', saveBounds);
  mainWindow.on('move', saveBounds);

  if (isSmoke) {
    const errors = [];
    const timer = setTimeout(() => {
      console.error('SMOKE_TIMEOUT', errors);
      app.exit(1);
    }, 25000);

    mainWindow.webContents.on('console-message', (ev) => {
      const lvl = ev && typeof ev.level === 'number' ? ev.level : 0;
      const text = ev && typeof ev.message === 'string' ? ev.message : '';
      if (lvl >= 3) errors.push(text);
    });
    mainWindow.webContents.on('render-process-gone', () => {
      clearTimeout(timer);
      console.error('RENDER_PROCESS_GONE');
      app.exit(1);
    });

    mainWindow.webContents.once('did-finish-load', async () => {
      try {
        if (shotDir) fs.mkdirSync(shotDir, { recursive: true });
        const snap = async (name) => {
          if (!shotDir) return;
          await mainWindow.webContents.executeJavaScript('new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(() => setTimeout(r, 60))))');
          const img = await mainWindow.webContents.capturePage();
          fs.writeFileSync(path.join(shotDir, `${name}.png`), img.toPNG());
        };

        await mainWindow.webContents.executeJavaScript(`new Promise(r => setTimeout(r, 250))`);
        await snap('01_login');

        const res1 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            const verText = (document.querySelector('.brand-ver') && document.querySelector('.brand-ver').textContent) || '';
            document.getElementById('login-demo').click();
            await wait(550);
            const mainActive = document.getElementById('view-main').classList.contains('active');
            const kpiLessons = document.getElementById('kpi-lessons').textContent;
            const kpiAvg = document.getElementById('kpi-avg').textContent;
            const radarRows = document.querySelectorAll('#home-radar-list .radar-row').length;
            const testRows = document.querySelectorAll('#home-tests-list .test-row').length;
            const hasHomeAttendance = document.querySelectorAll('#home-attendance-summary .visit-stat-pill').length === 3;
            return { verText, mainActive, kpiLessons, kpiAvg, radarRows, testRows, hasHomeAttendance };
          })();
        `);
        await snap('02_dashboard');

        const res2 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.nav-item[data-tab="lessons"]').click();
            await wait(220);
            const bubbles = document.querySelectorAll('#lessons-stage .bubble-node').length;
            const firstBubble = document.querySelector('#lessons-stage .bubble-node');
            if (firstBubble) firstBubble.click();
            await wait(120);
            const inspectorTitle = document.getElementById('inspector-title').textContent;
            const icsRes = window.MySchoolAPI.buildWeekIcs(window.MySchoolAPI.buildDemoData().lessons, new Date());
            const icsOk = Boolean(icsRes && icsRes.count >= 4 && icsRes.content.includes('BEGIN:VCALENDAR') && icsRes.content.includes('BEGIN:VEVENT') && icsRes.content.includes('END:VCALENDAR'));
            return { bubbles, inspectorTitle, icsOk };
          })();
        `);
        await snap('03_lessons');
        await mainWindow.webContents.executeJavaScript(`
          document.getElementById('btn-export-ics').click();
        `);

        const res2b = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('#lessons-view-seg [data-view="cable"]').click();
            await wait(160);
            const cableItems = document.querySelectorAll('#lessons-stage .cable-item').length;
            return { cableItems };
          })();
        `);
        await snap('03b_lessons_cable');

        await mainWindow.webContents.executeJavaScript(`
          document.querySelector('#lessons-view-seg [data-view="bubbles"]').click();
        `);

        const res3 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.nav-item[data-tab="homeworks"]').click();
            await wait(150);
            const hwCards = document.querySelectorAll('#homeworks-list .hw-card').length;
            const urgencyBadges = document.querySelectorAll('#homeworks-list .badge-overdue, #homeworks-list .badge-today').length;
            const gdzPills = document.querySelectorAll('#homeworks-list .btn-gdz-pill').length;
            return { hwCards, urgencyBadges, gdzPills };
          })();
        `);
        await snap('04_homeworks');

        const res4 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.nav-item[data-tab="marks"]').click();
            await wait(240);
            const solar = document.getElementById('solar-canvas').getBoundingClientRect();
            document.querySelector('.solar-time-btn[data-days="30"]').click();
            await wait(140);
            const hudText = document.getElementById('solar-hud').textContent || '';
            const timeMachineOk = hudText.includes('+30д');
            return { solarW: solar.width, solarH: solar.height, timeMachineOk };
          })();
        `);
        await snap('05_marks_3d');

        const res5 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.marks-subtab[data-sub="subjects"]').click();
            await wait(200);
            const subjCards = document.querySelectorAll('#marks-subjects-list .subj-card').length;
            const hasWeight5 = document.querySelectorAll('#marks-subjects-list [data-w="5"]').length > 0;
            const hasGoal460 = document.querySelectorAll('#marks-subjects-list [data-goal="4.60"]').length > 0;
            const hasDynamicsSvg = document.querySelectorAll('#marks-dynamics-svg svg.dynamics-svg path').length >= 2;
            const hasSparklines = document.querySelectorAll('#marks-subjects-list svg.subj-spark').length >= 1;
            return { subjCards, hasWeight5, hasGoal460, hasDynamicsSvg, hasSparklines };
          })();
        `);
        await snap('06_marks_subjects');

        const res5c = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.marks-subtab[data-sub="finals"]').click();
            await wait(160);
            const finalsRows = document.querySelectorAll('#marks-finals-table tbody tr').length;
            return { finalsRows };
          })();
        `);
        await snap('06c_marks_finals');

        const res5b = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.nav-item[data-tab="focus"]').click();
            await wait(180);
            const hasFocus60 = Boolean(document.querySelector('.focus-preset[data-min="60"]')) && Boolean(document.getElementById('focus-stat-sessions'));
            const visitRows = document.querySelectorAll('#visits-list .visit-row').length;
            document.querySelector('.bell-preset-btn[data-preset="SHORTENED_35"]').click();
            await wait(80);
            const firstEndShort = (document.querySelector('#bells-editor .bell-end') && document.querySelector('#bells-editor .bell-end').value) || '';
            document.querySelector('.bell-preset-btn[data-preset="STANDARD_830"]').click();
            await wait(80);
            return { hasFocus60, visitRows, bellPresetOk: firstEndShort === '09:05' };
          })();
        `);
        await snap('06b_focus');

        const res6 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.querySelector('.nav-item[data-tab="settings"]').click();
            await wait(150);
            const settingsPanes = document.querySelectorAll('#settings-nav .settings-nav-btn').length;
            const blocked = await window.myschool.apiRequest({ url: 'http://127.0.0.1:1/secret' });
            const blockedExt = await window.myschool.openExternal('https://evil.example.com/phish');
            const blockedYandex = await window.myschool.openExternal('https://yandex.ru/search/?text=site:gdz.ru');
            const blockedGdzPath = await window.myschool.fetchGdzPage('/../etc/passwd');
            const gdzDirectOk = window.MySchoolAPI.findBestGdzTaskUrl(
              '/class-9/algebra/makarichev-14/',
              '<a href="/class-9/algebra/makarichev-14/task-412/">412</a>',
              { kind: 'EXERCISE', number: '412' }
            ) === 'https://gdz.ru/class-9/algebra/makarichev-14/task-412/';
            const badProxy = await window.myschool.setProxy({ routeMode: 'CUSTOM_PROXY', proxyHost: 'evil.com;http://inject', proxyPort: 8080 });
            document.querySelector('.settings-nav-btn[data-cat="configs"]').click();
            await wait(80);
            const ta = document.getElementById('c-json');
            ta.value = JSON.stringify({ network: { proxyHost: '"><img src=x onerror=window.__xss=1>' } });
            document.getElementById('c-import').click();
            await wait(80);
            document.getElementById('modal-close').click();
            document.querySelector('.settings-nav-btn[data-cat="network"]').click();
            await wait(80);
            const xssClean = !window.__xss && document.querySelectorAll('#settings-detail img').length === 0;
            // Cleanly reset config & test density + custom threshold before clean settings screenshot
            document.querySelector('.settings-nav-btn[data-cat="configs"]').click();
            await wait(60);
            document.getElementById('c-reset').click();
            await wait(60);
            document.querySelector('.settings-nav-btn[data-cat="appearance"]').click();
            await wait(80);
            document.querySelector('[data-th="4.60"]').click();
            await wait(60);
            const thresholdUpdated = document.getElementById('s-gpa-custom').value === '4.60';
            document.querySelector('[data-th="4.65"]').click();
            await wait(60);
            return { settingsPanes, blockedStatus: blocked && blocked.status, blockedExtStatus: blockedExt && blockedExt.status, blockedYandexStatus: blockedYandex && blockedYandex.status, blockedGdzPathStatus: blockedGdzPath && blockedGdzPath.status, gdzDirectOk, proxyBlocked: badProxy && !badProxy.ok, xssClean, thresholdUpdated };
          })();
        `);
        await snap('07_settings');

        const res7 = await mainWindow.webContents.executeJavaScript(`
          (async () => {
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            document.getElementById('btn-shortcuts').click();
            await wait(120);
            const shortcutsCount = document.querySelectorAll('#modal-body .shortcut-row').length;
            return { shortcutsCount };
          })();
        `);
        await snap('08_shortcuts_modal');

        await mainWindow.webContents.executeJavaScript(`
          (async () => {
            document.getElementById('modal-close').click();
            document.getElementById('btn-cmd-palette').click();
          })();
        `);
        await mainWindow.webContents.executeJavaScript(`new Promise(r => setTimeout(r, 140))`);
        await snap('09_command_palette');

        const summary = Object.assign({}, res1, res2, res2b, res3, res4, res5, res5c, res5b, res6, res7);
        clearTimeout(timer);
        if (
          summary.verText !== 'v9.1.1' ||
          !summary.mainActive ||
          summary.radarRows < 1 ||
          summary.testRows < 1 ||
          !summary.hasHomeAttendance ||
          summary.bubbles < 4 ||
          !summary.icsOk ||
          summary.cableItems < 4 ||
          summary.hwCards < 1 ||
          summary.urgencyBadges < 1 ||
          summary.gdzPills < 3 ||
          summary.solarW < 100 ||
          !summary.timeMachineOk ||
          summary.subjCards < 1 ||
          !summary.hasWeight5 ||
          !summary.hasGoal460 ||
          !summary.hasDynamicsSvg ||
          !summary.hasSparklines ||
          summary.finalsRows < 4 ||
          !summary.hasFocus60 ||
          summary.visitRows < 4 ||
          !summary.bellPresetOk ||
          summary.settingsPanes < 6 ||
          summary.blockedStatus !== 403 ||
          summary.blockedExtStatus !== 403 ||
          summary.blockedYandexStatus !== 403 ||
          summary.blockedGdzPathStatus !== 403 ||
          !summary.gdzDirectOk ||
          !summary.proxyBlocked ||
          !summary.xssClean ||
          !summary.thresholdUpdated ||
          summary.shortcutsCount < 6 ||
          errors.length > 0
        ) {
          console.error('SMOKE_ASSERT_FAIL', JSON.stringify(summary), errors);
          app.exit(1);
          return;
        }
        console.log('ELECTRON_SMOKE_PASS', JSON.stringify(summary));
        app.exit(0);
      } catch (e) {
        clearTimeout(timer);
        console.error('SMOKE_ERR', e);
        app.exit(1);
      }
    });
  }

  mainWindow.loadFile(path.join(__dirname, 'src', 'index.html'));
  mainWindow.on('close', (event) => {
    const cfg = readJsonStore('config');
    if (!isSmoke && !isQuitting && tray && cfg && cfg.minimizeToTray) {
      event.preventDefault();
      mainWindow.hide();
    }
  });
  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

app.on('second-instance', () => {
  if (mainWindow) {
    if (mainWindow.isMinimized()) mainWindow.restore();
    mainWindow.show();
    mainWindow.focus();
  }
});

app.whenReady().then(() => {
  if (!IS_SMOKE) setupTray();
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

ipcMain.on('window:minimize', () => {
  if (mainWindow) mainWindow.minimize();
});

ipcMain.on('window:maximize', () => {
  if (!mainWindow) return;
  if (mainWindow.isMaximized()) mainWindow.unmaximize();
  else mainWindow.maximize();
});

ipcMain.on('window:close', () => {
  if (mainWindow) mainWindow.close();
});

ipcMain.handle('storage:read', async (_, name) => readJsonStore(name));
ipcMain.handle('storage:write', async (_, name, data) => writeJsonStore(name, data));

ipcMain.handle('notify:show', async (_, { title, body }) => {
  try {
    if (Notification.isSupported()) {
      new Notification({ title: String(title || 'MySchool Clean'), body: String(body || '') }).show();
    }
    return true;
  } catch {
    return false;
  }
});

ipcMain.handle('net:set-proxy', async (_, cfg) => {
  try {
    if (!cfg || cfg.routeMode !== 'CUSTOM_PROXY' || !cfg.proxyHost) {
      await session.defaultSession.setProxy({ mode: 'direct' });
      return { ok: true, mode: 'direct' };
    }
    const cleanHost = String(cfg.proxyHost).trim();
    if (!/^[a-zA-Z0-9._:\[\]-]{1,255}$/.test(cleanHost)) {
      await session.defaultSession.setProxy({ mode: 'direct' });
      return { ok: false, error: 'Некорректный формат хоста прокси' };
    }
    const scheme = cfg.proxyIsSocks ? 'socks5' : 'http';
    const port = Math.max(1, Math.min(65535, Number(cfg.proxyPort) || 8080));
    const proxyRules = `${scheme}://${cleanHost}:${port}`;
    await session.defaultSession.setProxy({ proxyRules });
    return { ok: true, mode: proxyRules };
  } catch (err) {
    return { ok: false, error: String(err) };
  }
});

ipcMain.handle('export:save-ics', async (_, opts) => {
  try {
    const content = String((opts && opts.content) || '');
    if (!content.includes('BEGIN:VCALENDAR') || content.length > 2 * 1024 * 1024) {
      return { ok: false, error: 'Некорректное содержимое файла календаря' };
    }
    const rawName = path.basename(String((opts && opts.filename) || 'myschool-schedule.ics'));
    const safeBase = rawName.replace(/[^a-zA-Z0-9._-]/g, '_').replace(/^\.+/, '') || 'myschool-schedule';
    const safeName = safeBase.endsWith('.ics') ? safeBase : `${safeBase}.ics`;

    if (IS_SMOKE) {
      const target = path.join(app.getPath('userData'), safeName);
      fs.writeFileSync(target, content, 'utf8');
      return { ok: true, path: target };
    }

    const defaultDir = app.getPath('downloads') || app.getPath('documents') || os.homedir();
    const res = await dialog.showSaveDialog(mainWindow || undefined, {
      title: 'Экспорт расписания (.ics)',
      defaultPath: path.join(defaultDir, safeName),
      filters: [{ name: 'Календарь iCalendar (*.ics)', extensions: ['ics'] }]
    });
    if (res.canceled || !res.filePath) {
      return { ok: false, cancelled: true };
    }
    fs.writeFileSync(res.filePath, content, 'utf8');
    return { ok: true, path: res.filePath };
  } catch (err) {
    return { ok: false, error: String(err) };
  }
});

const ALLOWED_EXTERNAL_HOSTS = new Set([
  'gdz.ru',
  'www.gdz.ru'
]);

const GDZ_PAGE_PATH_RE = /^\/class-(?:1[01]|[1-9])\/[a-z0-9_-]+(?:\/[a-z0-9_-]+)?\/$/i;
const gdzPageCache = new Map();

ipcMain.handle('gdz:fetch-page', async (_, relPath) => {
  const clean = String(relPath || '').trim();
  if (!clean || clean.includes('..') || clean.includes('?') || clean.includes('#') || !GDZ_PAGE_PATH_RE.test(clean)) {
    return { ok: false, status: 403, error: 'Invalid GDZ page path' };
  }
  const cacheKey = clean.toLowerCase();
  if (gdzPageCache.has(cacheKey)) {
    return { ok: true, status: 200, html: gdzPageCache.get(cacheKey) };
  }
  if (IS_SMOKE) {
    return { ok: false, status: 0, error: 'Offline smoke mode' };
  }
  const controller = new AbortController();
  const tid = setTimeout(() => controller.abort(), 3500);
  try {
    const res = await net.fetch(`https://gdz.ru${clean}`, {
      method: 'GET',
      headers: {
        'Accept': 'text/html,application/xhtml+xml',
        'Accept-Language': 'ru-RU,ru;q=0.9',
        'User-Agent': 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36'
      },
      signal: controller.signal
    });
    if (!res.ok) {
      return { ok: false, status: res.status };
    }
    const html = await res.text();
    if (html && html.length <= 2 * 1024 * 1024) {
      if (gdzPageCache.size >= 64) {
        const firstKey = gdzPageCache.keys().next().value;
        if (firstKey) gdzPageCache.delete(firstKey);
      }
      gdzPageCache.set(cacheKey, html);
    }
    return { ok: true, status: res.status, html };
  } catch (err) {
    return { ok: false, status: 0, error: String(err) };
  } finally {
    clearTimeout(tid);
  }
});

ipcMain.handle('shell:open-external', async (_, rawUrl) => {
  try {
    const u = new URL(String(rawUrl || ''));
    if (u.protocol !== 'https:' || !ALLOWED_EXTERNAL_HOSTS.has(u.hostname.toLowerCase())) {
      return { ok: false, status: 403, error: 'Blocked external host' };
    }
    if (!IS_SMOKE) {
      await shell.openExternal(u.toString());
    }
    return { ok: true, url: u.toString() };
  } catch {
    return { ok: false, status: 403, error: 'Invalid external URL' };
  }
});

const ALLOWED_API_HOSTS = new Set([
  'school.mos.ru',
  'dnevnik.mos.ru',
  'login.mos.ru',
  'authedu.mosreg.ru',
  'myschool.mosreg.ru'
]);

function isAllowedApiUrl(rawUrl) {
  try {
    const u = new URL(String(rawUrl || ''));
    return u.protocol === 'https:' && ALLOWED_API_HOSTS.has(u.hostname.toLowerCase());
  } catch {
    return false;
  }
}

ipcMain.handle('api:request', async (_, { url, method = 'GET', headers = {}, body = null }) => {
  if (!isAllowedApiUrl(url)) {
    return { ok: false, status: 403, error: 'Blocked disallowed URL host' };
  }
  const upperMethod = String(method || 'GET').toUpperCase();
  const isIdempotent = upperMethod === 'GET' || upperMethod === 'HEAD';
  const attempt = async () => {
    const controller = new AbortController();
    const tid = setTimeout(() => controller.abort(), 20000);
    try {
      const res = await net.fetch(url, {
        method: upperMethod,
        headers,
        body: body ? (typeof body === 'string' ? body : JSON.stringify(body)) : undefined,
        signal: controller.signal
      });
      const text = await res.text();
      let json = null;
      try { json = JSON.parse(text); } catch {}
      return { ok: res.ok, status: res.status, text, json };
    } finally {
      clearTimeout(tid);
    }
  };
  try {
    return await attempt();
  } catch (firstErr) {
    if (!isIdempotent) {
      return { ok: false, status: 0, error: String(firstErr) };
    }
    try {
      return await attempt();
    } catch (err) {
      return { ok: false, status: 0, error: String(err || firstErr) };
    }
  }
});

function randomPkceVerifier(len = 80) {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
  const bytes = crypto.randomBytes(len);
  let out = '';
  for (let i = 0; i < len; i++) out += chars[bytes[i] % chars.length];
  return out;
}

ipcMain.handle('auth:open-oauth', async (_, opts) => {
  const diary = (opts && opts.diary) || 'mosreg';
  const mode = (opts && opts.mode) || 'esia';
  const isMosreg = diary === 'mosreg';

  let mesClientId = '';
  let mesClientSecret = '';
  let mesCodeVerifier = '';
  let authUrl = '';
  const state = crypto.randomUUID();

  if (isMosreg) {
    const endpoint = mode === 'password'
      ? 'https://authedu.mosreg.ru/v3/auth/kauth/login'
      : 'https://authedu.mosreg.ru/v3/auth/esia/login';
    authUrl = `${endpoint}?redirect_url=${encodeURIComponent('dnevnik-mes://authRegionRedirect')}&state=${state}`;
  } else {
    // Register PKCE client against login.mos.ru exactly like MESLoginService.kt
    try {
      const regRes = await net.fetch('https://login.mos.ru/sps/oauth/register', {
        method: 'POST',
        headers: {
          'Authorization': MES_AUTH_ISSUER,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          software_id: 'dnevnik.mos.ru',
          device_type: 'android_phone',
          software_statement: MES_SOFTWARE_STATEMENT
        })
      });
      if (!regRes.ok) {
        return { ok: false, error: `Ошибка регистрации mos.ru: HTTP ${regRes.status}` };
      }
      const regJson = await regRes.json();
      mesClientId = regJson.client_id || '';
      mesClientSecret = regJson.client_secret || '';
      if (!mesClientId || !mesClientSecret) {
        return { ok: false, error: 'mos.ru не вернул client_id / client_secret' };
      }
      mesCodeVerifier = randomPkceVerifier(80);
      const challenge = crypto.createHash('sha256').update(mesCodeVerifier).digest('base64url');
      const params = new URLSearchParams({
        scope: 'birthday contacts openid profile snils blitz_change_password blitz_user_rights blitz_qr_auth',
        access_type: 'offline',
        response_type: 'code',
        client_id: mesClientId,
        redirect_uri: 'dnevnik-mes://oauth2redirect',
        prompt: 'login',
        code_challenge: challenge,
        code_challenge_method: 'S256',
        bip_action_hint: 'used_sms'
      });
      authUrl = `https://login.mos.ru/sps/oauth/ae?${params.toString()}`;
    } catch (err) {
      return { ok: false, error: `Ошибка регистрации mos.ru: ${String(err)}` };
    }
  }

  return new Promise((resolve) => {
    const authWin = new BrowserWindow({
      width: 520,
      height: 760,
      parent: mainWindow || undefined,
      modal: true,
      backgroundColor: '#000000',
      title: isMosreg ? 'Вход в Мою школу МО' : 'Вход в МЭШ',
      webPreferences: {
        nodeIntegration: false,
        contextIsolation: true,
        partition: `oauth-${state}`
      }
    });

    authWin.webContents.setWindowOpenHandler(({ url }) => {
      if (url && !authWin.isDestroyed()) {
        authWin.loadURL(url);
      }
      return { action: 'deny' };
    });

    let settled = false;
    const finish = (payload) => {
      if (settled) return;
      settled = true;
      if (!authWin.isDestroyed()) authWin.close();
      resolve(payload);
    };

    const inspectUrl = async (targetUrl) => {
      if (!targetUrl) return false;
      if (targetUrl.startsWith('dnevnik-mes://') || targetUrl.includes('code=') || targetUrl.includes('token=')) {
        try {
          const parsed = new URL(targetUrl.replace('dnevnik-mes://', 'https://local.redirect/'));
          const code = parsed.searchParams.get('code');
          const directToken = parsed.searchParams.get('token') || parsed.searchParams.get('access_token');
          const retState = parsed.searchParams.get('state') || state;

          if (directToken) {
            finish({ ok: true, token: directToken, diary });
            return true;
          }
          if (code) {
            if (isMosreg) {
              const exRes = await net.fetch(`https://authedu.mosreg.ru/v3/auth/token?code=${encodeURIComponent(code)}&state=${encodeURIComponent(retState)}`);
              const exJson = await exRes.json();
              if (exJson && exJson.token) {
                finish({ ok: true, token: exJson.token, diary });
                return true;
              }
              finish({ ok: false, error: 'Не удалось обменять код на токен Моей школы МО' });
              return true;
            } else {
              const basic = Buffer.from(`${mesClientId}:${mesClientSecret}`).toString('base64');
              const form = new URLSearchParams({
                grant_type: 'authorization_code',
                redirect_uri: 'dnevnik-mes://oauth2redirect',
                code,
                code_verifier: mesCodeVerifier
              });
              const teRes = await net.fetch('https://login.mos.ru/sps/oauth/te', {
                method: 'POST',
                headers: {
                  'Authorization': `Basic ${basic}`,
                  'Content-Type': 'application/x-www-form-urlencoded'
                },
                body: form.toString()
              });
              const teJson = await teRes.json();
              const mosToken = teJson && teJson.access_token;
              const refreshToken = (teJson && teJson.refresh_token) || '';
              if (!mosToken) {
                finish({ ok: false, error: 'Ошибка получения mos.ru токена' });
                return true;
              }
              const sudirRes = await net.fetch('https://school.mos.ru/v3/auth/sudir/auth', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                  user_authentication_for_mobile_request: { mos_access_token: mosToken }
                })
              });
              const sudirJson = await sudirRes.json();
              const meshToken = sudirJson && sudirJson.user_authentication_for_mobile_response && sudirJson.user_authentication_for_mobile_response.mesh_access_token;
              if (meshToken) {
                finish({
                  ok: true,
                  token: meshToken,
                  diary,
                  refreshToken,
                  clientId: mesClientId,
                  clientSecret: mesClientSecret
                });
              } else {
                finish({ ok: false, error: 'Ошибка обмена mos.ru -> МЭШ токена' });
              }
              return true;
            }
          }
        } catch (err) {
          finish({ ok: false, error: String(err) });
          return true;
        }
      }
      return false;
    };

    authWin.webContents.on('will-redirect', (event, url) => {
      if (url.startsWith('dnevnik-mes://')) {
        event.preventDefault();
        inspectUrl(url);
      }
    });
    authWin.webContents.on('will-navigate', (event, url) => {
      if (url.startsWith('dnevnik-mes://')) {
        event.preventDefault();
        inspectUrl(url);
      }
    });
    authWin.webContents.on('did-fail-load', (_, _errCode, _errDesc, validatedURL) => {
      if (validatedURL && validatedURL.startsWith('dnevnik-mes://')) {
        inspectUrl(validatedURL);
      }
    });
    authWin.on('closed', () => {
      if (!settled) resolve({ ok: false, cancelled: true });
    });
    authWin.loadURL(authUrl);
  });
});

ipcMain.handle('auth:refresh', async (_, sessionAuth) => {
  try {
    if (!sessionAuth || !sessionAuth.token) return { ok: false };
    if (sessionAuth.diary === 'mosreg') {
      const res = await net.fetch('https://authedu.mosreg.ru/v2/token/refresh', {
        method: 'GET',
        headers: { 'Authorization': `Bearer ${sessionAuth.token}` }
      });
      const raw = (await res.text()).trim().replace(/^"|"$/g, '');
      if (!res.ok || !raw) return { ok: false };
      let tok = raw;
      if (raw.startsWith('{')) {
        const j = JSON.parse(raw);
        tok = j.token || j.access_token || j.jwt || '';
      }
      if (!tok || tok.split('.').length < 3) return { ok: false };
      return { ok: true, token: tok };
    }
    if (sessionAuth.refreshToken && sessionAuth.clientId && sessionAuth.clientSecret) {
      const basic = Buffer.from(`${sessionAuth.clientId}:${sessionAuth.clientSecret}`).toString('base64');
      const form = new URLSearchParams({
        grant_type: 'refresh_token',
        refresh_token: sessionAuth.refreshToken
      });
      const teRes = await net.fetch('https://login.mos.ru/sps/oauth/te', {
        method: 'POST',
        headers: {
          'Authorization': `Basic ${basic}`,
          'Content-Type': 'application/x-www-form-urlencoded'
        },
        body: form.toString()
      });
      const teJson = await teRes.json();
      if (!teJson || !teJson.access_token) return { ok: false };
      const sudirRes = await net.fetch('https://school.mos.ru/v3/auth/sudir/auth', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          user_authentication_for_mobile_request: { mos_access_token: teJson.access_token }
        })
      });
      const sudirJson = await sudirRes.json();
      const meshToken = sudirJson && sudirJson.user_authentication_for_mobile_response && sudirJson.user_authentication_for_mobile_response.mesh_access_token;
      if (!meshToken) return { ok: false };
      return { ok: true, token: meshToken, refreshToken: teJson.refresh_token || sessionAuth.refreshToken };
    }
    return { ok: false };
  } catch (err) {
    return { ok: false, error: String(err) };
  }
});

function isPrivateLanIpv4(rawHost) {
  const parts = String(rawHost || '').trim().split('.');
  if (parts.length !== 4) return false;
  const nums = parts.map((p) => (/^\d+$/.test(p) ? Number(p) : -1));
  if (nums.some((n) => n < 0 || n > 255)) return false;
  const [a, b] = nums;
  return a === 10 || (a === 192 && b === 168) || (a === 172 && b >= 16 && b <= 31);
}

function getLocalPrivateIpv4Prefixes() {
  const ifaces = os.networkInterfaces();
  const out = [];
  for (const list of Object.values(ifaces)) {
    for (const addr of list || []) {
      if (addr && addr.family === 'IPv4' && !addr.internal && isPrivateLanIpv4(addr.address)) {
        out.push(addr.address);
      }
    }
  }
  return out;
}

function probeWatchHost(ip, port) {
  return new Promise((resolve) => {
    const sock = new tcpNet.Socket();
    let settled = false;
    let buf = '';
    const done = (ok) => {
      if (settled) return;
      settled = true;
      try { sock.destroy(); } catch {}
      resolve(ok ? ip : null);
    };
    sock.setTimeout(320);
    sock.on('timeout', () => done(false));
    sock.on('error', () => done(false));
    sock.connect(port, ip, () => {
      sock.write(`GET /ping HTTP/1.1\r\nHost: ${ip}:${port}\r\nConnection: close\r\n\r\n`);
    });
    sock.on('data', (chunk) => {
      buf += chunk.toString('utf8');
      if (buf.includes('myschool-watch')) done(true);
    });
    sock.on('end', () => done(buf.includes('myschool-watch')));
  });
}

ipcMain.handle('watch:discover', async (_, opts) => {
  const port = Math.max(1, Math.min(65535, Number(opts && opts.port) || 8788));
  const localIps = getLocalPrivateIpv4Prefixes();
  for (const localIp of localIps) {
    const prefix = localIp.slice(0, localIp.lastIndexOf('.'));
    const myLast = Number(localIp.slice(localIp.lastIndexOf('.') + 1));
    const hosts = [];
    for (let i = 1; i <= 254; i++) {
      if (i !== myLast) hosts.push(`${prefix}.${i}`);
    }
    for (let idx = 0; idx < hosts.length; idx += 48) {
      const batch = hosts.slice(idx, idx + 48);
      const res = await Promise.all(batch.map((ip) => probeWatchHost(ip, port)));
      const found = res.find(Boolean);
      if (found) return { ok: true, ip: found, port };
    }
  }
  return { ok: false, error: 'Часы не найдены в Wi-Fi. Откройте «Вход по Wi-Fi» на часах или введите IP вручную.' };
});

ipcMain.handle('watch:pair', async (_, opts) => {
  const rawHost = String((opts && opts.ip) || '').trim().replace(/^https?:\/\//, '').split(':')[0];
  const port = Math.max(1, Math.min(65535, Number(opts && opts.port) || 8788));
  const pin = String((opts && opts.pin) || '').trim();
  if (!isPrivateLanIpv4(rawHost)) {
    return { ok: false, error: 'Укажите локальный Wi-Fi IP часов (например 192.168.0.74).' };
  }
  if (pin.length < 4) {
    return { ok: false, error: 'Введите 4-значный PIN с экрана часов.' };
  }
  const auth = readJsonStore('auth');
  if (!auth || !auth.token || auth.demo) {
    return { ok: false, error: 'Сначала войдите в реальный аккаунт на ПК (не в демо-режим).' };
  }
  const diary = auth.diary === 'mes' ? 'mes' : 'myschool';
  const body = new URLSearchParams({ pin, diary, secret: auth.token }).toString();

  return await new Promise((resolve) => {
    const req = http.request({
      hostname: rawHost,
      port,
      path: '/pair',
      method: 'POST',
      timeout: 7000,
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded; charset=utf-8',
        'Content-Length': Buffer.byteLength(body)
      }
    }, (res) => {
      res.resume();
      if (res.statusCode >= 200 && res.statusCode < 300) {
        resolve({ ok: true, message: `Аккаунт передан на часы (${rawHost})` });
      } else {
        resolve({ ok: false, error: `Часы отклонили вход (HTTP ${res.statusCode}). Проверьте PIN.` });
      }
    });
    req.on('timeout', () => {
      req.destroy();
      resolve({ ok: false, error: 'Таймаут подключения к часам. Проверьте Wi-Fi.' });
    });
    req.on('error', (err) => {
      resolve({ ok: false, error: `Ошибка сети: ${err.message}` });
    });
    req.write(body);
    req.end();
  });
});
