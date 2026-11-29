// Fiyat grafiği: çizilerek açılış, parmakla gezinme, iki parmakla ölçme, sürüklenebilir alarm çizgileri

import { fmt, pct } from './flap.js';

const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
const C = { up: '#4CC38A', down: '#EE6A52', ink: '#F1EBDA', mute: 'rgba(241,235,218,0.42)', grid: 'rgba(241,235,218,0.07)', brass: '#D3AE5B', font: '"Barlow Condensed", sans-serif' };
// renkler ve yazı tipi seçili temadan gelir
function themeColors() {
  const cs = getComputedStyle(document.body), v = (n, d) => cs.getPropertyValue(n).trim() || d;
  C.up = v('--up', C.up); C.down = v('--down', C.down); C.brass = v('--brass', C.brass); C.font = v('--disp', C.font);
  const pro = document.body.classList.contains('th-pro');
  C.ink = pro ? '#F1F5F9' : '#F1EBDA';
  C.mute = pro ? 'rgba(148,163,184,0.9)' : 'rgba(241,235,218,0.42)';
  C.grid = pro ? 'rgba(148,163,184,0.12)' : 'rgba(241,235,218,0.07)';
}
const hexA = (h, a) => { const m = /^#?([0-9a-f]{6})$/i.exec(h); if (!m) return `rgba(76,195,138,${a})`; const n = parseInt(m[1], 16); return `rgba(${n >> 16},${(n >> 8) & 255},${n & 255},${a})`; };
const MON = ['Oca', 'Şub', 'Mar', 'Nis', 'May', 'Haz', 'Tem', 'Ağu', 'Eyl', 'Eki', 'Kas', 'Ara'];
const DAY = ['Paz', 'Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt'];
const pad = (n) => String(n).padStart(2, '0');

export function timeLabel(t, rangeId, long) {
  const d = new Date(t);
  if (rangeId === '1G') return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
  if (rangeId === '1H') return long ? `${DAY[d.getDay()]} ${d.getDate()} ${MON[d.getMonth()]} ${pad(d.getHours())}:00` : `${DAY[d.getDay()]} ${pad(d.getHours())}:00`;
  if (rangeId === '5Y' || rangeId === '1Y') return long ? `${d.getDate()} ${MON[d.getMonth()]} ${d.getFullYear()}` : `${MON[d.getMonth()]} ${String(d.getFullYear()).slice(2)}`;
  return `${d.getDate()} ${MON[d.getMonth()]}${long ? ` ${d.getFullYear()}` : ''}`;
}

export function createChart(wrap, hooks) {
  const cv = document.createElement('canvas');
  const tip = document.createElement('div'); tip.className = 'tip'; tip.hidden = true;
  const dot = document.createElement('div'); dot.className = 'livedot'; dot.hidden = true;
  wrap.append(cv, tip, dot);
  const ctx = cv.getContext('2d');
  let W = 0, H = 0, dpr = 1;
  let pts = [], rangeId = '1G', prog = 1, from = null, morph = 1, alarms = [], marks = [];
  let scrub = null, pair = null, dragA = null, raf = 0;
  const PAD = { l: 6, r: 58, t: 18, b: 26 };

  function resize() {
    const r = wrap.getBoundingClientRect();
    dpr = Math.min(2.5, window.devicePixelRatio || 1);
    W = r.width; H = r.height;
    cv.width = Math.round(W * dpr); cv.height = Math.round(H * dpr);
    cv.style.width = `${W}px`; cv.style.height = `${H}px`;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    draw();
  }
  new ResizeObserver(resize).observe(wrap);

  function bounds() {
    let lo = Infinity, hi = -Infinity;
    for (const p of pts) { if (p.v < lo) lo = p.v; if (p.v > hi) hi = p.v; }
    for (const a of alarms) if (a.type === 'ref') { lo = Math.min(lo, a.value); hi = Math.max(hi, a.value); } else if (a.type !== 'chg') { const near = Math.abs(a.value - pts[pts.length - 1].v) / pts[pts.length - 1].v < 0.25; if (near) { lo = Math.min(lo, a.value); hi = Math.max(hi, a.value); } }
    const m = (hi - lo) * 0.12 || hi * 0.002;
    return [lo - m, hi + m];
  }
  const X = (i) => PAD.l + (W - PAD.l - PAD.r) * (pts.length > 1 ? i / (pts.length - 1) : 0.5);
  let yLo = 0, yHi = 1;
  const Y = (v) => PAD.t + (H - PAD.t - PAD.b) * (1 - (v - yLo) / (yHi - yLo || 1));
  const V = (y) => yLo + (1 - (y - PAD.t) / (H - PAD.t - PAD.b)) * (yHi - yLo);

  function resample(arr, n) {
    if (!arr.length) return Array(n).fill(0);
    return Array.from({ length: n }, (_, i) => { const x = i / (n - 1) * (arr.length - 1), a = Math.floor(x), f = x - a; return arr[a] * (1 - f) + (arr[Math.min(arr.length - 1, a + 1)] ?? arr[a]) * f; });
  }

  function draw() {
    if (!W) return;
    ctx.clearRect(0, 0, W, H);
    if (!pts.length) return;
    themeColors();
    [yLo, yHi] = bounds();
    const up = pts[pts.length - 1].v >= pts[0].v, col = up ? C.up : C.down;
    // ızgara
    ctx.font = `500 11px ${C.font}`; ctx.textBaseline = 'middle';
    for (let k = 0; k <= 3; k++) {
      const v = yLo + (yHi - yLo) * (0.1 + k * 0.8 / 3), y = Y(v);
      ctx.strokeStyle = C.grid; ctx.lineWidth = 1; ctx.beginPath(); ctx.moveTo(PAD.l, y); ctx.lineTo(W - PAD.r + 6, y); ctx.stroke();
      ctx.fillStyle = C.mute; ctx.textAlign = 'left'; ctx.fillText(fmt(v), W - PAD.r + 10, y);
    }
    ctx.textAlign = 'center'; ctx.textBaseline = 'alphabetic';
    for (let k = 0; k < 4; k++) {
      const i = Math.round((pts.length - 1) * (0.08 + k * 0.28));
      ctx.fillStyle = C.mute; ctx.fillText(timeLabel(pts[i].t, rangeId), X(i), H - 8);
    }
    // çizgi (açılış ve geçiş animasyonu)
    const n = pts.length, cut = Math.max(1, Math.floor((n - 1) * prog));
    const ys = pts.map((p) => Y(p.v));
    let yy = ys;
    if (from && morph < 1) {
      const fy = resample(from, n), e = 1 - Math.pow(1 - morph, 3);
      yy = ys.map((y, i) => fy[i] + (y - fy[i]) * e);
    }
    ctx.beginPath();
    for (let i = 0; i <= cut; i++) (i ? ctx.lineTo : ctx.moveTo).call(ctx, X(i), yy[i]);
    const g = ctx.createLinearGradient(0, PAD.t, 0, H - PAD.b);
    g.addColorStop(0, hexA(col, 0.26));
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.save();
    ctx.lineTo(X(cut), H - PAD.b); ctx.lineTo(X(0), H - PAD.b); ctx.closePath();
    ctx.fillStyle = g; ctx.fill();
    ctx.restore();
    ctx.beginPath();
    for (let i = 0; i <= cut; i++) (i ? ctx.lineTo : ctx.moveTo).call(ctx, X(i), yy[i]);
    ctx.strokeStyle = col; ctx.lineWidth = 2; ctx.lineJoin = 'round'; ctx.lineCap = 'round';
    ctx.shadowColor = col; ctx.shadowBlur = 8; ctx.stroke(); ctx.shadowBlur = 0;

    if (prog >= 1 && morph >= 1) {
      // en yüksek / en düşük
      let hi = 0, lo = 0;
      pts.forEach((p, i) => { if (p.v > pts[hi].v) hi = i; if (p.v < pts[lo].v) lo = i; });
      ctx.font = `500 11px ${C.font}`;
      for (const [i, top] of [[hi, true], [lo, false]]) {
        const x = X(i), y = ys[i], tx = Math.min(W - PAD.r - 30, Math.max(PAD.l + 30, x));
        ctx.fillStyle = C.ink; ctx.beginPath(); ctx.arc(x, y, 2.6, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = C.mute; ctx.textAlign = 'center';
        ctx.fillText(fmt(pts[i].v), tx, top ? y - 8 : y + 16);
      }
      // gönderim işaretleri
      for (const m of marks) {
        if (m.t < pts[0].t || m.t > pts[n - 1].t) continue;
        let i = 0; while (i < n - 1 && pts[i].t < m.t) i++;
        const x = X(i);
        ctx.strokeStyle = 'rgba(211,174,91,0.45)'; ctx.setLineDash([2, 3]);
        ctx.beginPath(); ctx.moveTo(x, ys[i]); ctx.lineTo(x, H - PAD.b); ctx.stroke(); ctx.setLineDash([]);
        ctx.fillStyle = C.brass; ctx.beginPath(); ctx.arc(x, H - PAD.b, 3.5, 0, Math.PI * 2); ctx.fill();
      }
      // alarm çizgileri
      for (const a of alarms) {
        if (a.type === 'chg') continue;
        const y = Y(a.value);
        if (y < PAD.t - 4 || y > H - PAD.b + 4) continue;
        if (a.type === 'ref') {
          ctx.strokeStyle = 'rgba(241,235,218,0.4)'; ctx.lineWidth = 1; ctx.setLineDash([3, 4]);
          ctx.beginPath(); ctx.moveTo(PAD.l, y); ctx.lineTo(W - PAD.r + 4, y); ctx.stroke(); ctx.setLineDash([]);
          ctx.font = `600 12px ${C.font}`; ctx.fillStyle = 'rgba(241,235,218,0.7)'; ctx.textAlign = 'left'; ctx.textBaseline = 'bottom';
          ctx.fillText(a.label || '', PAD.l + 4, y - 3); ctx.textBaseline = 'alphabetic';
          continue;
        }
        ctx.strokeStyle = a.active ? C.brass : 'rgba(211,174,91,0.35)'; ctx.lineWidth = dragA && dragA.a === a ? 2 : 1.2;
        ctx.setLineDash([6, 5]); ctx.beginPath(); ctx.moveTo(PAD.l, y); ctx.lineTo(W - PAD.r + 4, y); ctx.stroke(); ctx.setLineDash([]);
        const label = `${a.type === 'up' ? '▲' : a.type === 'near' ? '◆' : '▼'} ${fmt(a.value)}`;
        ctx.font = `600 12px ${C.font}`;
        const tw = ctx.measureText(label).width + 12;
        ctx.fillStyle = a.active ? C.brass : '#5a4d2e';
        roundRect(W - tw - 2, y - 10, tw, 20, 6); ctx.fill();
        ctx.fillStyle = '#1A1407'; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
        ctx.fillText(label, W - tw / 2 - 2, y + 0.5); ctx.textBaseline = 'alphabetic';
      }
    }
    // gezinme
    if (scrub) {
      ctx.strokeStyle = 'rgba(241,235,218,0.5)'; ctx.lineWidth = 1;
      const idx = scrub.map((s) => s.i);
      if (idx.length === 2) {
        const [a, b] = idx.sort((p, q) => p - q);
        ctx.fillStyle = 'rgba(241,235,218,0.06)'; ctx.fillRect(X(a), PAD.t, X(b) - X(a), H - PAD.t - PAD.b);
      }
      for (const i of idx) {
        ctx.beginPath(); ctx.moveTo(X(i), PAD.t - 6); ctx.lineTo(X(i), H - PAD.b); ctx.stroke();
        ctx.fillStyle = '#121315'; ctx.beginPath(); ctx.arc(X(i), ys[i], 6, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = col; ctx.beginPath(); ctx.arc(X(i), ys[i], 4, 0, Math.PI * 2); ctx.fill();
      }
    }
    // canlı nokta
    if (prog >= 1 && !scrub) {
      dot.hidden = false; dot.style.transform = `translate(${X(n - 1) - 5}px, ${ys[n - 1] - 5}px)`; dot.style.setProperty('--c', col);
    } else dot.hidden = true;
  }
  function roundRect(x, y, w, h, r) {
    ctx.beginPath(); ctx.moveTo(x + r, y); ctx.arcTo(x + w, y, x + w, y + h, r); ctx.arcTo(x + w, y + h, x, y + h, r); ctx.arcTo(x, y + h, x, y, r); ctx.arcTo(x, y, x + w, y, r); ctx.closePath();
  }

  function animateIn(isMorph) {
    cancelAnimationFrame(raf);
    if (reduced) { prog = 1; morph = 1; draw(); return; }
    const t0 = performance.now(), dur = isMorph ? 480 : 950;
    const step = (t) => {
      const k = Math.min(1, (t - t0) / dur);
      if (isMorph) { morph = k; prog = 1; } else { prog = 1 - Math.pow(1 - k, 2.2); morph = 1; }
      draw();
      if (k < 1) raf = requestAnimationFrame(step);
      else { from = null; hooks.drawn && hooks.drawn(); }
    };
    raf = requestAnimationFrame(step);
  }

  /* ---------- dokunma ---------- */
  const ptrs = new Map();
  const idxAt = (x) => Math.max(0, Math.min(pts.length - 1, Math.round((x - PAD.l) / (W - PAD.l - PAD.r) * (pts.length - 1))));
  const local = (e) => { const r = cv.getBoundingClientRect(); return [e.clientX - r.left, e.clientY - r.top]; };
  let lastIdx = [];
  function updateScrub() {
    const s = [...ptrs.values()].slice(0, 2).map((p) => ({ i: idxAt(p.x) }));
    scrub = s;
    const ids = s.map((x) => x.i);
    if (ids.join() !== lastIdx.join()) { lastIdx = ids; hooks.tick && hooks.tick(); }
    if (s.length === 1) {
      const p = pts[s[0].i];
      tip.hidden = false;
      tip.innerHTML = `<b>${fmt(p.v)}</b><span>${timeLabel(p.t, rangeId, true)}</span>`;
      placeTip(X(s[0].i));
      hooks.scrub && hooks.scrub(p);
    } else {
      const [a, b] = ids.sort((x, y) => x - y), pa = pts[a], pb = pts[b], d = pb.v - pa.v;
      const days = Math.max(0, Math.round((pb.t - pa.t) / 864e5));
      const span = rangeId === '1G' ? `${Math.round((pb.t - pa.t) / 60000)} dk` : rangeId === '1H' ? `${Math.round((pb.t - pa.t) / 3600000)} saat` : `${days} gün`;
      tip.hidden = false;
      tip.innerHTML = `<b class="${d >= 0 ? 'up' : 'down'}">${d >= 0 ? '+' : ''}${fmt(d)} <small>${pct(d / pa.v * 100)}</small></b><span>${span}</span>`;
      placeTip((X(a) + X(b)) / 2);
      hooks.scrub && hooks.scrub(pb, pa);
    }
    draw();
  }
  function placeTip(x) {
    const w = tip.offsetWidth || 120;
    tip.style.transform = `translateX(${Math.max(0, Math.min(W - w, x - w / 2))}px)`;
  }
  cv.addEventListener('pointerdown', (e) => {
    if (!pts.length) return;
    const [x, y] = local(e);
    cv.setPointerCapture(e.pointerId);
    // alarm çizgisine yakınsa sürükle
    if (ptrs.size === 0) {
      for (const a of alarms) {
        if (a.type === 'chg' || a.type === 'ref') continue;
        if (Math.abs(Y(a.value) - y) < 16 && x > W * 0.35) { dragA = { a, id: e.pointerId }; hooks.tick && hooks.tick(); draw(); return; }
      }
    }
    ptrs.set(e.pointerId, { x, y });
    updateScrub();
  });
  cv.addEventListener('pointermove', (e) => {
    const [x, y] = local(e);
    if (dragA && dragA.id === e.pointerId) {
      const v = V(Math.max(PAD.t, Math.min(H - PAD.b, y)));
      const prev = dragA.a.value; dragA.a.value = +v.toPrecision(6);
      if (Math.floor(prev * 200 / pts[0].v) !== Math.floor(v * 200 / pts[0].v)) hooks.tick && hooks.tick();
      tip.hidden = false; tip.innerHTML = `<b>${dragA.a.type === 'up' ? '▲' : dragA.a.type === 'near' ? '◆' : '▼'} ${fmt(dragA.a.value)}</b><span>Alarm</span>`; placeTip(W - 140);
      draw(); return;
    }
    if (!ptrs.has(e.pointerId)) return;
    ptrs.set(e.pointerId, { x, y });
    updateScrub();
  });
  const up = (e) => {
    if (dragA && dragA.id === e.pointerId) { const a = dragA.a; dragA = null; tip.hidden = true; draw(); hooks.alarmMoved && hooks.alarmMoved(a); return; }
    ptrs.delete(e.pointerId);
    if (ptrs.size) { updateScrub(); return; }
    scrub = null; lastIdx = []; tip.hidden = true; draw();
    hooks.scrubEnd && hooks.scrubEnd();
  };
  cv.addEventListener('pointerup', up);
  cv.addEventListener('pointercancel', up);

  return {
    set(newPts, rId, opts = {}) {
      const keep = opts.morph && pts.length && newPts.length;
      if (keep) { [yLo, yHi] = bounds(); from = pts.map((p) => Y(p.v)); }
      pts = newPts; rangeId = rId; pair = opts.pair || pair;
      if (keep) { [yLo, yHi] = bounds(); animateIn(true); } else { prog = 0; animateIn(false); }
    },
    live(v) {
      if (!pts.length) return;
      // gün içi grafikte son noktayı canlı güncelle
      pts[pts.length - 1] = { ...pts[pts.length - 1], v };
      draw();
    },
    alarms(a) { alarms = a; draw(); },
    marks(m) { marks = m; draw(); },
    clear() { pts = []; draw(); dot.hidden = true; },
    resize,
  };
}
