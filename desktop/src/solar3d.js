(function () {
  const PLANETS = [
    { id: 'Mercury', name: 'Меркурий', primary: '#B8C0CC', secondary: '#6B7482', rim: '#E4EAF2', weight: 0.24, orbit: 0.19, craters: true, j2000Lon: 252.25, periodDays: 87.969 },
    { id: 'Venus', name: 'Венера', primary: '#F2CF88', secondary: '#C58A48', rim: '#FFEBC2', weight: 0.32, orbit: 0.27, bands: true, j2000Lon: 181.98, periodDays: 224.701 },
    { id: 'Earth', name: 'Земля', primary: '#4CA8FF', secondary: '#1A4F8B', rim: '#AEE2FF', weight: 0.33, orbit: 0.35, earth: true, j2000Lon: 100.46, periodDays: 365.256 },
    { id: 'Mars', name: 'Марс', primary: '#EC7452', secondary: '#8C3121', rim: '#FFB296', weight: 0.25, orbit: 0.43, craters: true, mars: true, j2000Lon: 355.45, periodDays: 686.98 },
    { id: 'Jupiter', name: 'Юпитер', primary: '#E6BA8A', secondary: '#A46B48', rim: '#FFE0BE', weight: 0.58, orbit: 0.58, bands: true, spot: true, j2000Lon: 34.40, periodDays: 4332.59 },
    { id: 'Saturn', name: 'Сатурн', primary: '#F3DDA2', secondary: '#B3965B', rim: '#FFF2CE', weight: 0.50, orbit: 0.72, bands: true, rings: true, j2000Lon: 49.94, periodDays: 10759.22 },
    { id: 'Uranus', name: 'Уран', primary: '#88EDFA', secondary: '#3E98AD', rim: '#D2FAFF', weight: 0.36, orbit: 0.85, rings: true, j2000Lon: 313.23, periodDays: 30688.5 },
    { id: 'Neptune', name: 'Нептун', primary: '#567CFF', secondary: '#1E328A', rim: '#A6BCFF', weight: 0.36, orbit: 0.96, bands: true, j2000Lon: 304.88, periodDays: 60182.0 }
  ];

  const J2000_MS = Date.UTC(2000, 0, 1, 12, 0, 0);

  function computeHeliocentricAngleRad(p, epochMs) {
    const daysSinceJ2000 = (epochMs - J2000_MS) / 86400000;
    const deg = ((p.j2000Lon + (daysSinceJ2000 / p.periodDays) * 360) % 360 + 360) % 360;
    return ((deg - 90) * Math.PI) / 180;
  }

  function createStarSphere(count = 260) {
    const stars = [];
    for (let i = 0; i < count; i++) {
      const t = (i * 2.39996) % (Math.PI * 2);
      const u = ((i / count) * 2) - 1;
      const s = Math.sqrt(Math.max(0, 1 - u * u));
      stars.push({
        x: s * Math.cos(t),
        y: u,
        z: s * Math.sin(t),
        r: 0.75 + (i % 3) * 0.42,
        a: 0.22 + ((i * 17) % 62) / 100,
        phase: (i * 0.73) % (Math.PI * 2)
      });
    }
    return stars;
  }

  function createAsteroidBelt(count = 130) {
    const rocks = [];
    for (let i = 0; i < count; i++) {
      const angle = (i / count) * Math.PI * 2 + ((i * 19) % 13) * 0.015;
      const radius = 0.485 + ((i * 31) % 29) / 29 * 0.045;
      const yOff = (((i * 11) % 17) - 8) * 0.0022;
      rocks.push({
        angle,
        radius,
        yOff,
        alpha: 0.16 + ((i * 23) % 30) / 100
      });
    }
    return rocks;
  }

  function project3D(x, y, z, yawDeg, pitchDeg, cx, cy, baseScale) {
    const yaw = (yawDeg * Math.PI) / 180;
    const pitch = (pitchDeg * Math.PI) / 180;
    const cosY = Math.cos(yaw), sinY = Math.sin(yaw);
    const cosP = Math.cos(pitch), sinP = Math.sin(pitch);
    const rx = x * cosY - z * sinY;
    const rz0 = x * sinY + z * cosY;
    const ry = y * cosP - rz0 * sinP;
    const rz = y * sinP + rz0 * cosP;
    const dist = Math.max(300, baseScale * 3.8);
    if (rz >= dist * 0.86) return { x: cx, y: cy, z: rz, scale: 0, visible: false };
    const scale = Math.min(3.0, Math.max(0.35, dist / Math.max(dist * 0.14, dist - rz)));
    return { x: cx + rx * scale, y: cy + ry * scale, z: rz, scale, visible: true };
  }

  function drawSun(ctx, cx, cy, r, monoMode) {
    const sg = ctx.createRadialGradient(cx, cy, 1, cx, cy, r * 2.55);
    if (monoMode) {
      sg.addColorStop(0, 'rgba(255,255,255,0.48)');
      sg.addColorStop(0.42, 'rgba(255,255,255,0.16)');
      sg.addColorStop(1, 'rgba(0,0,0,0)');
    } else {
      sg.addColorStop(0, 'rgba(255,247,220,0.58)');
      sg.addColorStop(0.42, 'rgba(255,207,112,0.24)');
      sg.addColorStop(1, 'rgba(0,0,0,0)');
    }
    ctx.fillStyle = sg;
    ctx.beginPath(); ctx.arc(cx, cy, r * 2.55, 0, Math.PI * 2); ctx.fill();

    // Opaque photosphere (occludes planets behind it)
    ctx.save();
    ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.clip();
    const pg = ctx.createRadialGradient(cx - r * 0.15, cy - r * 0.15, r * 0.08, cx, cy, r * 1.15);
    if (monoMode) {
      pg.addColorStop(0, '#FFFFFF');
      pg.addColorStop(0.55, '#E4E4E4');
      pg.addColorStop(0.85, '#9A9A9A');
      pg.addColorStop(1, '#3D3D3D');
    } else {
      pg.addColorStop(0, '#FFFFFF');
      pg.addColorStop(0.45, '#FFF0B8');
      pg.addColorStop(0.82, '#FFBF59');
      pg.addColorStop(1, '#D67322');
    }
    ctx.fillStyle = pg;
    ctx.fillRect(cx - r, cy - r, r * 2, r * 2);
    ctx.restore();
  }

  function drawEarthMoon(ctx, cx, cy, pr, pitchDeg, spin, frontHalf) {
    if (pr < 5) return;
    const ang = (spin * 5 * Math.PI) / 180;
    const sinA = Math.sin(ang);
    const isFront = sinA >= 0;
    if (isFront !== frontHalf) return;
    const tilt = Math.min(0.72, Math.max(0.22, Math.abs(Math.sin((pitchDeg * Math.PI) / 180))));
    const orbitRx = pr * 1.85;
    const orbitRy = orbitRx * tilt;
    const mx = cx + Math.cos(ang) * orbitRx;
    const my = cy + sinA * orbitRy;
    const mr = Math.max(1.6, pr * 0.22 * (0.88 + 0.24 * ((sinA + 1) * 0.5)));
    const mg = ctx.createRadialGradient(mx - mr * 0.3, my - mr * 0.3, mr * 0.1, mx, my, mr * 1.3);
    mg.addColorStop(0, '#F0F3F8');
    mg.addColorStop(0.6, '#B5BDC9');
    mg.addColorStop(1, '#3E444E');
    ctx.fillStyle = mg;
    ctx.beginPath();
    ctx.arc(mx, my, mr, 0, Math.PI * 2);
    ctx.fill();
  }

  function drawRingHalf(ctx, cx, cy, pr, pitchDeg, frontHalf, rim, isSaturn, sunUx, sunUy, monoMode) {
    const tilt = Math.min(0.78, Math.max(0.16, Math.abs(Math.sin((pitchDeg * Math.PI) / 180))));
    const outerRx = pr * (isSaturn ? 2.42 : 1.85);
    const outerRy = outerRx * tilt;
    const cassiniRx = pr * 1.98;
    const cassiniRy = cassiniRx * tilt;
    const innerRx = pr * 1.58;
    const innerRy = innerRx * tilt;
    const startA = frontHalf ? 0 : Math.PI;
    const endA = frontHalf ? Math.PI : Math.PI * 2;
    ctx.save();
    ctx.translate(cx, cy);
    ctx.rotate(-0.24);
    ctx.strokeStyle = monoMode ? '#E5E5E5' : rim;
    ctx.globalAlpha = frontHalf ? 0.72 : 0.34;
    ctx.lineWidth = Math.max(1.3, pr * (isSaturn ? 0.22 : 0.11));
    ctx.beginPath();
    ctx.ellipse(0, 0, outerRx, outerRy, 0, startA, endA);
    ctx.stroke();

    if (isSaturn) {
      ctx.strokeStyle = '#020306';
      ctx.globalAlpha = frontHalf ? 0.85 : 0.60;
      ctx.lineWidth = Math.max(1.0, pr * 0.085);
      ctx.beginPath();
      ctx.ellipse(0, 0, cassiniRx, cassiniRy, 0, startA, endA);
      ctx.stroke();

      ctx.strokeStyle = '#FFFFFF';
      ctx.globalAlpha = frontHalf ? 0.56 : 0.24;
      ctx.lineWidth = Math.max(1.2, pr * 0.19);
      ctx.beginPath();
      ctx.ellipse(0, 0, innerRx, innerRy, 0, startA, endA);
      ctx.stroke();
    }

    if (!frontHalf) {
      const sAng = ((Math.atan2(-sunUy, -sunUx) % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2);
      const sStart = Math.max(Math.PI, sAng - 0.35);
      const sEnd = Math.min(Math.PI * 2, sAng + 0.35);
      if (sEnd > sStart) {
        ctx.strokeStyle = '#000';
        ctx.globalAlpha = 0.78;
        ctx.lineWidth = Math.max(2, pr * 0.34);
        ctx.beginPath();
        ctx.ellipse(0, 0, outerRx, outerRy, 0, sStart, sEnd);
        ctx.stroke();
      }
    }
    ctx.restore();
  }

  function drawPlanet(ctx, p, cx, cy, pr, sunX, sunY, yaw, pitch, spin, monoMode) {
    const lx = sunX - cx, ly = sunY - cy, len = Math.max(1, Math.hypot(lx, ly));
    const ux = lx / len, uy = ly / len;

    const rimCol = monoMode ? '#FFFFFF' : p.rim;
    const primaryCol = monoMode ? '#A6A6A6' : p.primary;
    const secondaryCol = monoMode ? '#4A4A4A' : p.secondary;

    if (p.rings) drawRingHalf(ctx, cx, cy, pr, pitch, false, rimCol, p.id === 'Saturn', ux, uy, monoMode);
    if (p.earth) drawEarthMoon(ctx, cx, cy, pr, pitch, spin, false);

    ctx.save();
    ctx.beginPath(); ctx.arc(cx, cy, pr, 0, Math.PI * 2); ctx.clip();
    const grad = ctx.createRadialGradient(cx + ux * pr * 0.42, cy + uy * pr * 0.42, pr * 0.08, cx, cy, pr * 1.42);
    grad.addColorStop(0, rimCol);
    grad.addColorStop(0.45, primaryCol);
    grad.addColorStop(0.80, secondaryCol);
    grad.addColorStop(1, '#030406');
    ctx.fillStyle = grad;
    ctx.fillRect(cx - pr, cy - pr, pr * 2, pr * 2);

    const pitchCurve = Math.sin((pitch * Math.PI) / 180) * pr * 0.32;
    if (p.bands && pr >= 4) {
      const count = p.id === 'Jupiter' ? 7 : 5;
      for (let b = 0; b < count; b++) {
        const frac = -0.7 + (b / (count - 1)) * 1.4;
        const ey = cy + frac * pr * 0.8;
        ctx.strokeStyle = b % 2 === 0 ? secondaryCol : rimCol;
        ctx.globalAlpha = 0.22;
        ctx.lineWidth = Math.max(1, pr * 0.12);
        ctx.beginPath();
        ctx.moveTo(cx - pr * 1.05, ey);
        ctx.quadraticCurveTo(cx, ey + pitchCurve * 0.7, cx + pr * 1.05, ey);
        ctx.stroke();
      }
      ctx.globalAlpha = 1;
    }

    if (p.spot && pr >= 7) {
      const th = ((yaw + spin) * Math.PI) / 180;
      if (Math.cos(th) > -0.15) {
        ctx.fillStyle = monoMode ? 'rgba(229, 83, 83, 0.75)' : 'rgba(214, 106, 74, 0.82)';
        ctx.beginPath();
        ctx.ellipse(cx + Math.sin(th) * pr * 0.56, cy + pr * 0.26, pr * 0.20, pr * 0.11, 0, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    if (p.earth && pr >= 5) {
      const th = ((yaw + spin) * Math.PI) / 180;
      const sh = Math.sin(th) * pr * 0.52;
      ctx.fillStyle = monoMode ? 'rgba(235, 235, 235, 0.52)' : 'rgba(61, 166, 104, 0.78)';
      ctx.beginPath(); ctx.ellipse(cx - pr * 0.2 + sh, cy - pr * 0.1, pr * 0.26, pr * 0.18, 0.2, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = 'rgba(255,255,255,0.88)';
      ctx.beginPath(); ctx.ellipse(cx, cy - pr * 0.88, pr * 0.42, pr * 0.11, 0, 0, Math.PI * 2); ctx.fill();
    }

    if (p.mars && pr >= 6) {
      ctx.fillStyle = 'rgba(255,255,255,0.82)';
      ctx.beginPath(); ctx.ellipse(cx, cy - pr * 0.88, pr * 0.34, pr * 0.10, 0, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = 'rgba(255,255,255,0.52)';
      ctx.beginPath(); ctx.ellipse(cx, cy + pr * 0.88, pr * 0.24, pr * 0.07, 0, 0, Math.PI * 2); ctx.fill();
    }
    ctx.restore();

    if (p.rings) drawRingHalf(ctx, cx, cy, pr, pitch, true, rimCol, p.id === 'Saturn', ux, uy, monoMode);
    if (p.earth) drawEarthMoon(ctx, cx, cy, pr, pitch, spin, true);
  }

  function formatIsoEpoch(epochMs) {
    const d = new Date(epochMs);
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }

  function mountSolar3D(canvas, hud, getMarks, getConfig, onSelectPlanet) {
    const ctx = canvas.getContext('2d');
    const stars = createStarSphere(250);
    const asteroids = createAsteroidBelt(130);
    const tooltip = document.getElementById('solar-tooltip');
    let yaw = 24, pitch = 38, zoom = 1.0, targetZoom = 1.0, panX = 0, panY = 0;
    let velYaw = 0, velPitch = 0;
    let dayOffset = 0;
    let paused = false;
    let monoMode = false;
    let dragging = false, moved = false, lastX = 0, lastY = 0;
    let pointerHold = null, wellStrength = 0, spin = 0;
    let lastBodies = [];

    function resize() {
      const rect = canvas.parentElement.getBoundingClientRect();
      const dpr = Math.min(2, window.devicePixelRatio || 1);
      canvas.width = Math.max(320, Math.floor(rect.width * dpr));
      canvas.height = Math.max(320, Math.floor(rect.height * dpr));
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }
    resize();
    window.addEventListener('resize', () => { if (isActive) resize(); });

    canvas.addEventListener('mousedown', (e) => {
      if (!isActive) return;
      dragging = true; moved = false;
      velYaw = 0; velPitch = 0;
      lastX = e.clientX; lastY = e.clientY;
      const rect = canvas.getBoundingClientRect();
      pointerHold = { x: e.clientX - rect.left, y: e.clientY - rect.top };
    });

    window.addEventListener('mousemove', (e) => {
      if (!isActive) return;
      const rect = canvas.getBoundingClientRect();
      const mx = e.clientX - rect.left, my = e.clientY - rect.top;
      if (dragging) {
        const dx = e.clientX - lastX, dy = e.clientY - lastY;
        if (Math.hypot(dx, dy) > 3) moved = true;
        lastX = e.clientX; lastY = e.clientY;
        if (e.shiftKey) {
          panX = Math.max(-600, Math.min(600, panX + dx));
          panY = Math.max(-600, Math.min(600, panY + dy));
        } else {
          yaw = (yaw + dx * 0.35) % 360;
          pitch = Math.max(-84, Math.min(84, pitch + dy * 0.28));
          velYaw = dx * 0.14;
          velPitch = dy * 0.08;
        }
        pointerHold = { x: mx, y: my };
      } else if (tooltip && mx >= 0 && my >= 0 && mx <= rect.width && my <= rect.height) {
        const hit = [...lastBodies].sort((a, b) => b.z - a.z).find((b) => Math.hypot(mx - b.x, my - b.y) <= Math.max(18, b.r));
        if (hit) {
          tooltip.classList.remove('hidden');
          tooltip.style.left = `${Math.min(rect.width - 170, mx + 14)}px`;
          tooltip.style.top = `${Math.max(8, my - 10)}px`;
          tooltip.textContent = hit.label;
        } else {
          tooltip.classList.add('hidden');
        }
      }
    });

    window.addEventListener('mouseup', (e) => {
      if (!isActive || !dragging) return;
      if (!moved) {
        const rect = canvas.getBoundingClientRect();
        const mx = e.clientX - rect.left, my = e.clientY - rect.top;
        const hit = [...lastBodies].sort((a, b) => b.z - a.z).find((b) => Math.hypot(mx - b.x, my - b.y) <= Math.max(20, b.r));
        if (hit && hit.planet && onSelectPlanet) onSelectPlanet(hit.planet, hit.mark);
      }
      dragging = false;
      pointerHold = null;
    });

    canvas.addEventListener('wheel', (e) => {
      if (!isActive) return;
      e.preventDefault();
      targetZoom = Math.max(0.55, Math.min(10.0, targetZoom * (e.deltaY < 0 ? 1.12 : 0.89)));
    }, { passive: false });

    function updateHud() {
      const epochMs = Date.now() + dayOffset * 86400000;
      const dateStr = formatIsoEpoch(epochMs);
      const epochLabel = dayOffset > 0 ? ` | +${dayOffset}д` : (dayOffset < 0 ? ` | ${dayOffset}д` : '');
      const pauseLabel = paused ? ' | Пауза' : '';
      hud.textContent = `${dateStr} | Азимут ${Math.round(((yaw % 360) + 360) % 360)} deg | Наклон ${Math.round(pitch)} deg | ${zoom.toFixed(1)}x${epochLabel}${pauseLabel}`;
    }

    let isActive = false;
    let rafId = null;

    function frame() {
      rafId = null;
      if (!isActive) return;
      const cfg = getConfig();
      const animOn = !cfg.effects || cfg.effects.animationsEnabled !== false;
      const dpr = Math.min(2, window.devicePixelRatio || 1);
      const w = canvas.width / dpr, h = canvas.height / dpr;

      // Smooth zoom & gentle rotational inertia
      zoom += (targetZoom - zoom) * (animOn ? 0.18 : 1);
      if (!dragging && animOn) {
        if (Math.abs(velYaw) > 0.01) {
          yaw = (yaw + velYaw) % 360;
          velYaw *= 0.90;
        }
        if (Math.abs(velPitch) > 0.01) {
          pitch = Math.max(-84, Math.min(84, pitch + velPitch));
          velPitch *= 0.88;
        }
      }

      if (animOn && !paused) {
        spin = (spin + 0.24) % 360;
      }
      const targetWell = (cfg.effects && cfg.effects.blackHoleStarsEnabled && pointerHold) ? 1 : 0;
      wellStrength += (targetWell - wellStrength) * 0.14;

      ctx.fillStyle = '#000';
      ctx.fillRect(0, 0, w, h);

      // 3D Starfield
      const fov = Math.max(w, h) * 0.62;
      const yR = (yaw * Math.PI) / 180, pR = (pitch * Math.PI) / 180;
      const cY = Math.cos(yR), sY = Math.sin(yR), cP = Math.cos(pR), sP = Math.sin(pR);
      const twinkleT = spin * 0.08;
      for (const st of stars) {
        const rx = st.x * cY - st.z * sY;
        const rz0 = st.x * sY + st.z * cY;
        const ry = st.y * cP - rz0 * sP;
        const rz = st.y * sP + rz0 * cP;
        if (rz < -0.15) continue;
        const denom = Math.max(0.35, 1.15 + rz);
        let sx = w * 0.5 + (rx / denom) * fov;
        let sy = h * 0.5 + (ry / denom) * fov;
        if (pointerHold && wellStrength > 0.01) {
          const dx = pointerHold.x - sx, dy = pointerHold.y - sy;
          const dist = Math.hypot(dx, dy);
          if (dist < 220 && dist > 1) {
            const f = 1 - dist / 220;
            sx += dx * f * f * wellStrength * 0.72;
            sy += dy * f * f * wellStrength * 0.72;
          }
        }
        const tw = animOn ? (0.82 + 0.18 * Math.sin(twinkleT + st.phase)) : 1;
        ctx.fillStyle = `rgba(255,255,255,${Math.min(0.95, (st.a * tw) / denom)})`;
        ctx.beginPath(); ctx.arc(sx, sy, Math.max(0.65, st.r / denom), 0, Math.PI * 2); ctx.fill();
      }

      const cx = w * 0.5 + panX, cy = h * 0.5 + panY;
      const sysR = Math.min(w, h) * 0.42 * zoom;

      // Subtle ecliptic axes crosshairs
      ctx.strokeStyle = 'rgba(255,255,255,0.05)';
      ctx.lineWidth = 1;
      for (const [ax1, az1, ax2, az2] of [[-1.04, 0, 1.04, 0], [0, -1.04, 0, 1.04]]) {
        const p1 = project3D(ax1 * sysR, 0, az1 * sysR, yaw, pitch, cx, cy, sysR);
        const p2 = project3D(ax2 * sysR, 0, az2 * sysR, yaw, pitch, cx, cy, sysR);
        if (p1.visible && p2.visible) {
          ctx.beginPath(); ctx.moveTo(p1.x, p1.y); ctx.lineTo(p2.x, p2.y); ctx.stroke();
        }
      }

      // Orbits
      for (const p of PLANETS) {
        ctx.strokeStyle = 'rgba(255,255,255,0.13)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        for (let i = 0; i <= 60; i++) {
          const a = (i / 60) * Math.PI * 2;
          const pt = project3D(Math.cos(a) * sysR * p.orbit, 0, Math.sin(a) * sysR * p.orbit, yaw, pitch, cx, cy, sysR);
          if (pt.visible) {
            if (i === 0) ctx.moveTo(pt.x, pt.y);
            else ctx.lineTo(pt.x, pt.y);
          }
        }
        ctx.stroke();
      }

      // Subtle 3D Asteroid Belt between Mars & Jupiter
      const beltSpin = (spin * 0.002);
      for (const rock of asteroids) {
        const a = rock.angle + beltSpin;
        const pt = project3D(
          Math.cos(a) * sysR * rock.radius,
          rock.yOff * sysR,
          Math.sin(a) * sysR * rock.radius,
          yaw, pitch, cx, cy, sysR
        );
        if (!pt.visible) continue;
        ctx.fillStyle = `rgba(255,255,255,${Math.min(0.42, rock.alpha * pt.scale * 0.75)})`;
        ctx.fillRect(pt.x, pt.y, Math.max(1, 1.2 * pt.scale), Math.max(1, 1.2 * pt.scale));
      }

      const sunProj = project3D(0, 0, 0, yaw, pitch, cx, cy, sysR);
      const sunR = Math.max(14, Math.min(110, sysR * 0.088 * sunProj.scale));
      const marks = getMarks();
      const epochMs = Date.now() + dayOffset * 86400000;

      const queue = [];
      if (sunProj.visible) queue.push({ isSun: true, z: sunProj.z, x: sunProj.x, y: sunProj.y, r: sunR, label: 'Солнце' });

      PLANETS.forEach((p, idx) => {
        const ang = computeHeliocentricAngleRad(p, epochMs);
        const pt = project3D(Math.cos(ang) * sysR * p.orbit, 0, Math.sin(ang) * sysR * p.orbit, yaw, pitch, cx, cy, sysR);
        if (!pt.visible) return;
        const pr = Math.min(sunR * 0.68, Math.max(5.5, sunR * p.weight * pt.scale));
        const mk = marks[idx] || null;
        queue.push({
          isSun: false,
          z: pt.z,
          x: pt.x,
          y: pt.y,
          r: pr,
          planet: p,
          mark: mk,
          label: mk ? `${p.name} · ${mk.subjectName}: ${mk.value}` : p.name
        });
      });

      queue.sort((a, b) => a.z - b.z);
      lastBodies = queue;

      const labelItems = [];
      for (const item of queue) {
        if (item.isSun) {
          drawSun(ctx, item.x, item.y, item.r, monoMode);
        } else {
          drawPlanet(ctx, item.planet, item.x, item.y, item.r, sunProj.x, sunProj.y, yaw, pitch, spin, monoMode);
          if (item.mark) {
            const numVal = Number(item.mark.value);
            const isLow = Number.isFinite(numVal) && numVal <= 3;
            ctx.strokeStyle = isLow ? 'rgba(229,83,83,0.85)' : 'rgba(255,255,255,0.68)';
            ctx.lineWidth = 1.2;
            ctx.beginPath(); ctx.arc(item.x, item.y, item.r * 1.44, 0, Math.PI * 2); ctx.stroke();

            const occluded = item.z < sunProj.z && Math.hypot(item.x - sunProj.x, item.y - sunProj.y) < sunR * 0.92;
            if (!occluded) {
              const text = `${String(item.mark.subjectName || '').slice(0, 11)} · ${item.mark.value}`;
              ctx.font = '11px ui-monospace, SFMono-Regular, Menlo, monospace';
              const tw = ctx.measureText(text).width;
              const padX = 7;
              const boxW = tw + padX * 2;
              const boxH = 20;
              const radOffset = (item.planet.rings ? item.r * 2.4 : item.r * 1.45) + 10;
              const rightX = item.x + radOffset;
              const leftX = Math.max(10, item.x - radOffset - boxW);
              const boxHitsOtherBody = (bx, by) => queue.some((other) => {
                if (other === item) return false;
                const or = other.r + 8;
                const nearestX = Math.max(bx, Math.min(other.x, bx + boxW));
                const nearestY = Math.max(by, Math.min(other.y, by + boxH));
                return Math.hypot(other.x - nearestX, other.y - nearestY) < or;
              });
              const lyInit = item.y - boxH * 0.5;
              const rightBad = rightX + boxW > w - 16 || boxHitsOtherBody(rightX, lyInit);
              const leftBad = leftX <= 10 || boxHitsOtherBody(leftX, lyInit);
              const placeLeft = rightBad && !leftBad;
              const lx = placeLeft ? leftX : rightX;
              labelItems.push({
                px: item.x,
                py: item.y,
                pr: item.r,
                lx,
                ly: lyInit,
                boxW,
                boxH,
                text,
                isLow,
                placeLeft
              });
            }
          }
        }
      }

      // Resolve vertical collisions between overlapping planet mark pills
      labelItems.sort((a, b) => a.ly - b.ly);
      for (let i = 1; i < labelItems.length; i++) {
        const cur = labelItems[i];
        for (let j = 0; j < i; j++) {
          const prev = labelItems[j];
          const horizOverlap = cur.lx < prev.lx + prev.boxW + 6 && cur.lx + cur.boxW + 6 > prev.lx;
          if (horizOverlap && Math.abs(cur.ly - prev.ly) < 22) {
            cur.ly = prev.ly + 23;
          }
        }
        cur.ly = Math.max(12, Math.min(h - 92, cur.ly));
      }

      // Draw crisp monochrome pill labels + subtle leader lines
      ctx.font = '11px ui-monospace, SFMono-Regular, Menlo, monospace';
      for (const lb of labelItems) {
        const edgeX = lb.placeLeft ? lb.lx + lb.boxW : lb.lx;
        const midY = lb.ly + lb.boxH * 0.5;
        ctx.strokeStyle = lb.isLow ? 'rgba(229,83,83,0.45)' : 'rgba(255,255,255,0.24)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(lb.px + (lb.placeLeft ? -lb.pr : lb.pr), lb.py);
        ctx.lineTo(edgeX, midY);
        ctx.stroke();

        ctx.fillStyle = 'rgba(6,6,6,0.86)';
        ctx.strokeStyle = lb.isLow ? 'rgba(229,83,83,0.65)' : 'rgba(255,255,255,0.24)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.roundRect(lb.lx, lb.ly, lb.boxW, lb.boxH, 5);
        ctx.fill();
        ctx.stroke();

        ctx.fillStyle = lb.isLow ? '#E55353' : '#FFFFFF';
        ctx.fillText(lb.text, lb.lx + 7, lb.ly + 13.5);
      }

      updateHud();
      if (isActive) {
        rafId = requestAnimationFrame(frame);
      }
    }

    function setActive(active) {
      const next = Boolean(active);
      if (next === isActive) {
        if (next) resize();
        return;
      }
      isActive = next;
      if (isActive) {
        resize();
        updateHud();
        if (!rafId) rafId = requestAnimationFrame(frame);
      } else {
        if (tooltip) tooltip.classList.add('hidden');
        if (rafId) {
          cancelAnimationFrame(rafId);
          rafId = null;
        }
      }
    }

    return {
      setActive,
      resize,
      setDayOffset: (days) => { dayOffset = Number(days) || 0; updateHud(); },
      getDayOffset: () => dayOffset,
      togglePause: () => { paused = !paused; updateHud(); return paused; },
      isPaused: () => paused,
      toggleMono: () => { monoMode = !monoMode; return monoMode; },
      isMono: () => monoMode,
      zoomIn: () => { targetZoom = Math.min(10.0, targetZoom * 1.35); updateHud(); },
      zoomOut: () => { targetZoom = Math.max(0.55, targetZoom * 0.74); updateHud(); },
      reset: () => { yaw = 24; pitch = 38; zoom = 1.0; targetZoom = 1.0; velYaw = 0; velPitch = 0; panX = 0; panY = 0; dayOffset = 0; paused = false; updateHud(); }
    };
  }

  window.Solar3D = { mountSolar3D };
})();
