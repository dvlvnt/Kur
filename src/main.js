import '@fontsource/barlow-condensed/500.css';
import '@fontsource/barlow-condensed/600.css';
import '@fontsource/barlow-condensed/700.css';
import '@fontsource-variable/schibsted-grotesk';
import '@fontsource-variable/figtree';
import '@fontsource/ibm-plex-sans/400.css';
import '@fontsource/ibm-plex-sans/500.css';
import '@fontsource/ibm-plex-sans/600.css';
import '@fontsource/ibm-plex-sans/700.css';
import './style.css';
import { animate, stagger } from 'motion';
import { Flap, fx, fmt, pct, dp } from './flap.js';
import { createChart, timeLabel } from './chart.js';
import { CURRENCIES, RANGES, quotes, series, setKey, hasKey, testKey, budget, DAILY, isCross } from './data.js';
import { setupDebts, remaining as debtLeft, amountTxt, premOf } from './debt.js';
import { setupHold } from './hold.js';
import { NATIVE, tick, statusBar, statusBarColor, onBackButton, saveBackup, autoBackup, bioAvailable, bioAuth, onAppState, schedulePlans, askPermission, notify, onNotificationTap, syncRunner, pullRunner } from './native.js';

const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
const $ = (id) => document.getElementById(id);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
const pad = (n) => String(n).padStart(2, '0');
const hm = (d) => `${pad(d.getHours())}:${pad(d.getMinutes())}`;
const code = (c) => (c === 'XAUG' ? 'ALTIN' : c === 'XAGG' ? 'GÜMÜŞ' : c);
const pname = (p) => `${code(p.b)}/${code(p.q)}`;
const cname = (c) => CURRENCIES[c] || c;

/* ---------- simgeler ---------- */
const SV = (d, s = 22, w = 1.8) => `<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${d}</svg>`;
const I = {
  bell: '<path d="M6 16V11a6 6 0 0112 0v5l1.5 2h-15z"/><path d="M10 20a2 2 0 004 0"/>',
  gear: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 00.3 1.8l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.8-.3 1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1.1-1.5 1.7 1.7 0 00-1.8.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.8 1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.5-1.1 1.7 1.7 0 00-.3-1.8l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.8.3H9a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5 1.7 1.7 0 001.8-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.8V9a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z"/>',
  swap: '<path d="M7 4v16M7 20l-3-3M7 20l3-3M17 20V4M17 4l-3 3M17 4l3 3"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  back: '<path d="M15 5l-7 7 7 7"/>',
  close: '<path d="M6 6l12 12M18 6L6 18"/>',
  send: '<path d="M4 12h12M12 6l6 6-6 6"/><path d="M20 5v14"/>',
  trash: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
  up: '<path d="M12 19V5M6 11l6-6 6 6"/>',
  gold: '<path d="M3 18l3-7h6l3 7z"/><path d="M9 11l2-5h6l3 7"/><path d="M15 18h6l-1-3"/>',
  search: '<circle cx="11" cy="11" r="6"/><path d="M20 20l-4.5-4.5"/>',
};

/* ---------- veri ---------- */
const KEY = 'kur.v1';
let S;
try { S = JSON.parse(localStorage.getItem(KEY) || 'null'); } catch { S = null; }
if (!S || typeof S !== 'object') S = {};
const DEF_PAIRS = [['EUR', 'TRY'], ['EUR', 'PLN'], ['PLN', 'TRY'], ['USD', 'TRY'], ['XAUG', 'TRY']];
S = {
  key: '', seen: false, sound: true, haptic: true, every: 1, theme: 'pro',
  summary: { on: true, h: 5, m: 30 },
  pairs: DEF_PAIRS.map(([b, q]) => ({ id: `${b}/${q}`, b, q })),
  conv: { amt: 100, b: 'EUR', q: 'TRY', more: [], fee: { p: 0, f: 0 } },
  weekly: { on: true }, peaks: {}, lock: false, mini: '',
  alarms: [], astate: {}, sends: [],
  ...S,
};
if (!S.v2) { S.theme = 'pro'; S.v2 = true; }
if (!Array.isArray(S.conv.more)) S.conv.more = [];
if (!S.conv.fee) S.conv.fee = { p: 0, f: 0 };
const save = () => { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch { /* dolu */ } };
setKey(S.key);
fx.sound = false; fx.haptic = S.haptic; fx.onTick = () => tick(false);

const Q = {};            // anlık fiyatlar
const last = {};         // son çizilen metin
let lastUpdate = 0, statusMode = '', marketOpen = true;

/* ---------- iskelet ---------- */
$('app').innerHTML = `
<div class="board-screen" id="home">
  <header class="top">
    <div class="brand"><span id="logo"></span><div class="wm"><b>Kur</b><span class="hstat" id="hstat"><i class="led"></i><span id="hstatTxt">Yükleniyor</span></span></div></div>
    <div class="tbtns">
      <button class="ib" id="bAlarms" aria-label="Alarmlar">${SV(I.bell)}<i id="aCount"></i></button>
      <button class="ib" id="bSettings" aria-label="Ayarlar">${SV(I.gear)}</button>
    </div>
  </header>
  <section class="conv" aria-label="Çevirici">
    <div class="cline">
      <button class="amt" id="cAmt" aria-label="Tutarı değiştir"><span id="fAmt"></span></button>
      <button class="cur" id="cB"></button>
    </div>
    <button class="swap" id="cSwap" aria-label="Para birimlerini değiştir">${SV(I.swap, 20)}</button>
    <div class="cline">
      <span class="res" id="fRes"></span>
      <button class="cur" id="cQ"></button>
    </div>
    <p class="crate" id="cRate"></p>
    <div class="cmore" id="cMore"></div>
    <div class="cact"><button class="cbtn" id="cAddCur">${SV(I.plus, 16)}<span>Para birimi</span></button><button class="cbtn" id="cFee"><span id="cFeeT">Kesinti yok</span></button></div>
  </section>
  <div class="sectitle"><h2>Kurlar</h2><button class="link" id="bAdd2">Kur ekle</button></div>
  <section class="boardwrap">
    <div class="bhead"><span class="bh1">Kur</span><span class="bh2">Fiyat</span><span class="bclock" id="bclock"></span></div>
    <div class="board" id="board" aria-label="Kurlar"></div>
  </section>
  <div class="boardfoot">
    <button class="addpair" id="bAdd">${SV(I.plus, 20)}<span>Kur ekle</span></button>
    <button class="addpair" id="bGold">${SV(I.gold, 20)}<span>Altın borcu</span></button>
    <button class="addpair" id="bSend">${SV(I.send, 20)}<span>Gönderim</span></button>
  </div>
  <section class="hold" id="hold"></section>
  <section class="debts" id="debts" hidden></section>
  <footer class="status" id="status"><i class="led"></i><span id="statusTxt">Yükleniyor</span></footer>
</div>
<div class="detail" id="detail" hidden></div>
<div class="banner" id="banner" hidden></div>
<div class="lock" id="lock" hidden>
  <div class="lkin">
    <span class="lklogo" id="lkLogo"></span>
    <p class="lkt">Kur kilitli</p>
    <button class="lkbtn" id="lkBtn" aria-label="Kilidi aç">${SV('<path d="M12 11v3"/><path d="M8.5 7.6A5 5 0 0 1 17 11v1.5"/><path d="M7 11a5 5 0 0 1 .3-1.7"/><path d="M7 14.5V11"/><path d="M10 20a9 9 0 0 0 2-6v-3a1 1 0 0 0-1-1"/><path d="M14 20.5c.6-1.6 1-3.4 1-5.5v-1"/><path d="M17 17.5V16"/><path d="M5 8a8 8 0 0 1 14-2.5"/>', 40, 1.6)}</button>
    <p class="lks">Açmak için dokun</p>
  </div>
</div>
`;

const logo = new Flap($('logo'), 3, { align: 'left' });
const fAmt = new Flap($('fAmt'), 7);
const fRes = new Flap($('fRes'), 11);

/* ---------- tabela satırları ---------- */
const rows = new Map();
function renderBoard() {
  const b = $('board');
  b.innerHTML = '';
  rows.clear();
  for (const p of S.pairs) {
    const el = document.createElement('div');
    el.className = 'row'; el.dataset.id = p.id;
    el.innerHTML = `<canvas class="spark" aria-hidden="true"></canvas>
      <div class="lab"><b>${esc(pname(p))}</b><span class="lflap"></span><small>${esc(cname(p.b))} → ${esc(cname(p.q))}</small></div>
      <div class="rp"><span class="price"></span><span class="pill"></span></div>`;
    b.appendChild(el);
    const r = { el, p, price: new Flap(el.querySelector('.price'), 9), pill: el.querySelector('.pill'), spark: el.querySelector('.spark'), pts: null,
      lab: new Flap(el.querySelector('.lflap'), 9, { align: 'left' }) };
    r.lab.set(pname(p).toLocaleUpperCase('tr'), { instant: true });
    rows.set(p.id, r);
    bindRow(r);
    if (Q[p.id]) paintRow(r, true);
    loadSpark(r);
  }
}
function changeOf(q) { return q && q.prev ? (q.v - q.prev) / q.prev * 100 : null; }
function paintRow(r, instant) {
  const q = Q[r.p.id];
  if (!q) { r.price.set('-', { instant }); r.pill.textContent = ''; return; }
  const c = changeOf(q);
  r.price.set(fmt(q.v), instant ? { instant: true } : {});
  const st = c == null ? 'd' : c > 0.05 ? 'u' : c < -0.05 ? 'w' : 's';
  const word = { u: 'Yükseldi', w: 'Düştü', s: 'Sabit', d: 'Günlük kur' }[st];
  const arrow = { u: '▲', w: '▼', s: '■', d: '' }[st];
  r.pill.innerHTML = `<i>${arrow}</i><span class="w">${word}</span>${c == null ? '' : `<span class="p">${pct(c)}</span>`}`;
  r.el.dataset.st = st;
  r.el.classList.toggle('stale', q.src === 'ff');
}
async function loadSpark(r) {
  try {
    const s = await series(r.p, '1A');
    r.pts = s.pts; drawSpark(r);
  } catch { /* yok */ }
}
function drawSpark(r) {
  const cv = r.spark, pts = r.pts;
  if (!pts || pts.length < 2) return;
  const w = cv.clientWidth, h = cv.clientHeight, d = Math.min(2, devicePixelRatio || 1);
  cv.width = w * d; cv.height = h * d;
  const c = cv.getContext('2d'); c.setTransform(d, 0, 0, d, 0, 0);
  let lo = Infinity, hi = -Infinity; for (const p of pts) { lo = Math.min(lo, p.v); hi = Math.max(hi, p.v); }
  const up = pts[pts.length - 1].v >= pts[0].v;
  c.beginPath();
  pts.forEach((p, i) => { const x = i / (pts.length - 1) * w, y = h - 6 - (p.v - lo) / (hi - lo || 1) * (h - 12); i ? c.lineTo(x, y) : c.moveTo(x, y); });
  const pro = S.theme === 'pro' || S.theme === 'spot', spot = S.theme === 'spot';
  c.strokeStyle = pro ? (up ? (spot ? '#1ED760' : '#34D399') : (spot ? '#F3727F' : '#F87171')) : (up ? 'rgba(76,195,138,0.32)' : 'rgba(238,106,82,0.32)'); c.lineWidth = pro ? 1.6 : 1.4; c.lineJoin = 'round'; c.stroke();
  c.lineTo(w, h); c.lineTo(0, h); c.closePath();
  const g = c.createLinearGradient(0, 0, 0, h);
  g.addColorStop(0, up ? `rgba(52,211,153,${pro ? 0.18 : 0.08})` : `rgba(248,113,113,${pro ? 0.18 : 0.08})`); g.addColorStop(1, 'rgba(0,0,0,0)');
  c.fillStyle = g; c.fill();
}

function bindRow(r) {
  let t = 0, long = false, sx = 0, sy = 0;
  r.el.addEventListener('pointerdown', (e) => {
    long = false; sx = e.clientX; sy = e.clientY;
    t = setTimeout(() => { long = true; tick(true); rowMenu(r.p); }, 520);
  });
  r.el.addEventListener('pointermove', (e) => { if (Math.hypot(e.clientX - sx, e.clientY - sy) > 8) clearTimeout(t); });
  r.el.addEventListener('pointerup', () => { clearTimeout(t); if (!long) { tick(false); openDetail(r.p); } });
  r.el.addEventListener('pointercancel', () => clearTimeout(t));
  r.el.addEventListener('contextmenu', (e) => e.preventDefault());
}

function rowMenu(p) {
  openSheet(pname(p), `
    <div class="menu">
      <button data-a="alarm">${SV(I.bell, 20)}<span>Alarm kur</span></button>
      <button data-a="top">${SV(I.up, 20)}<span>En üste taşı</span></button>
      <button data-a="del" class="danger">${SV(I.trash, 20)}<span>Tabeladan kaldır</span></button>
    </div>`, (sh, close) => {
    sh.querySelectorAll('[data-a]').forEach((b) => b.onclick = () => {
      const a = b.dataset.a; tick(true); close();
      if (a === 'alarm') setTimeout(() => alarmEditor(target(p.id)), 260);
      if (a === 'top') { S.pairs = [p, ...S.pairs.filter((x) => x.id !== p.id)]; save(); renderBoard(); }
      if (a === 'del') {
        const el = rows.get(p.id)?.el;
        const go = () => { S.pairs = S.pairs.filter((x) => x.id !== p.id); save(); renderBoard(); syncAll(); };
        if (el && !reduced) animate(el, { opacity: 0, transform: 'translateX(60px)', height: 0, paddingTop: 0, paddingBottom: 0 }, { duration: 0.3 }).then(go); else go();
      }
    });
  });
}

/* ---------- çevirici ---------- */
let convRate = null, convAt = 0;
async function refreshConv(force) {
  const { b, q } = S.conv;
  let r = Q[`${b}/${q}`] ? Q[`${b}/${q}`].v : Q[`${q}/${b}`] ? 1 / Q[`${q}/${b}`].v : null;
  if (r == null && (force || convRate == null || Date.now() - convAt > 10 * 60000)) {
    try { const x = await quotes([{ id: 'c', b, q }]); convRate = x.c ? x.c.v : null; convAt = Date.now(); } catch { convRate = null; }
    r = convRate;
  } else if (r == null) r = convRate;
  paintConv(r);
}
// kesinti: önce sabit ücret, sonra yüzde düşülür
const netAmt = (amt) => { const { p, f } = S.conv.fee; return Math.max(0, (amt - (f || 0)) * (1 - (p || 0) / 100)); };
const hasFee = () => (S.conv.fee.p || 0) > 0 || (S.conv.fee.f || 0) > 0;
const money2 = (v) => fmt(v, Math.abs(v) >= 10000 ? 0 : 2);
function feeTxt() {
  const { p, f } = S.conv.fee, parts = [];
  if (p > 0) parts.push(`%${p.toLocaleString('tr-TR', { maximumFractionDigits: 2 })}`);
  if (f > 0) parts.push(`${fmt(f, f % 1 ? 2 : 0)} ${code(S.conv.b)}`);
  return parts.join(' + ');
}
function paintConv(r) {
  const { amt, b, q } = S.conv;
  $('cB').textContent = code(b); $('cQ').textContent = code(q);
  fAmt.set(fmt(amt, amt % 1 ? 2 : 0));
  $('cFeeT').textContent = hasFee() ? `Kesinti ${feeTxt()}` : 'Kesinti yok';
  $('cFee').classList.toggle('on', hasFee());
  paintMore();
  if (r == null) { fRes.set('-'); $('cRate').textContent = 'Kur alınamadı'; return; }
  const net = netAmt(amt), v = net * r;
  fRes.set(money2(v));
  $('cRate').innerHTML = hasFee()
    ? `1 ${esc(code(b))} = ${fmt(r)} ${esc(code(q))}<span class="cfee">Kesintisiz ${money2(amt * r)} ${esc(code(q))} · fark ${money2(amt * r - v)}</span>`
    : `1 ${esc(code(b))} = ${fmt(r)} ${esc(code(q))}`;
}
// diğer para birimlerindeki karşılıklar
const moreRates = {};
function rateFrom(b, c) {
  if (b === c) return 1;
  if (Q[`${b}/${c}`]) return Q[`${b}/${c}`].v;
  if (Q[`${c}/${b}`]) return 1 / Q[`${c}/${b}`].v;
  const m = moreRates[`${b}/${c}`];
  return m && Date.now() - m.at < 10 * 60000 ? m.v : null;
}
let moreBusy = false;
async function loadMore() {
  const { b } = S.conv;
  const need = S.conv.more.filter((c) => rateFrom(b, c) == null).map((c) => ({ id: `${b}/${c}`, b, q: c }));
  if (!need.length || moreBusy) return;
  moreBusy = true;
  try { const r = await quotes(need); for (const p of need) if (r[p.id]) moreRates[p.id] = { v: r[p.id].v, at: Date.now() }; } catch { /* yok */ }
  moreBusy = false;
  paintMore();
}
function paintMore() {
  const { amt, b, q } = S.conv, box = $('cMore');
  const list = S.conv.more.filter((c) => c !== b && c !== q);
  if (!list.length) { box.innerHTML = ''; box.hidden = true; return; }
  box.hidden = false;
  const net = netAmt(amt);
  box.innerHTML = list.map((c) => {
    const r = rateFrom(b, c);
    return `<button class="cm" data-c="${esc(c)}"><span>${esc(code(c))}<small>${esc(cname(c))}</small></span><b>${r == null ? '…' : money2(net * r)}</b></button>`;
  }).join('');
  if (list.some((c) => rateFrom(b, c) == null)) loadMore();
}
$('cMore').addEventListener('click', (e) => {
  const x = e.target.closest('[data-c]'); if (!x) return;
  const c = x.dataset.c; tick(false);
  openSheet(`${code(c)} · ${cname(c)}`, `<div class="krow col"><button class="btn primary" id="cmMain">Ana karşılık yap</button><button class="btn ghost" id="cmDel">Listeden çıkar</button></div>`, (sh, close) => {
    sh.querySelector('#cmMain').onclick = () => { const old = S.conv.q; S.conv.q = c; S.conv.more = S.conv.more.map((y) => (y === c ? old : y)); save(); close(); convRate = null; refreshConv(true); };
    sh.querySelector('#cmDel').onclick = () => { S.conv.more = S.conv.more.filter((y) => y !== c); save(); close(); paintMore(); };
  });
});
$('cAddCur').onclick = () => pickCurrency('Bunu da göster', S.conv.q, (c) => {
  if (c === S.conv.b || c === S.conv.q || S.conv.more.includes(c)) { toast(`${code(c)} zaten gösteriliyor`); return; }
  S.conv.more = [...S.conv.more, c].slice(0, 6); save(); paintMore();
});
$('cFee').onclick = () => {
  tick(false);
  const f0 = S.conv.fee;
  openSheet('Gönderim kesintisi', `
    <p class="lead">Banka ya da gönderim servisinin aldığı ücreti yaz. Çevirici sonucu kesinti düşülmüş olarak gösterir.</p>
    <div class="form">
      <label>Yüzde kesinti<div class="fin"><input id="feP" inputmode="decimal" placeholder="0" value="${f0.p ? String(f0.p).replace('.', ',') : ''}"/><span class="unit">%</span></div></label>
      <label>Sabit ücret<div class="fin"><input id="feF" inputmode="decimal" placeholder="0" value="${f0.f ? String(f0.f).replace('.', ',') : ''}"/><span class="unit">${esc(code(S.conv.b))}</span></div></label>
    </div>
    <div class="opts four">${[0, 0.5, 1, 2].map((v) => `<button class="opt" data-p="${v}">${v ? `%${String(v).replace('.', ',')}` : 'Yok'}</button>`).join('')}</div>
    <div class="krow"><button class="btn primary" id="feOk">Kaydet</button>${hasFee() ? '<button class="btn ghost" id="feNo">Kesintiyi kaldır</button>' : ''}</div>`, (sh, close) => {
    const P = sh.querySelector('#feP'), F = sh.querySelector('#feF');
    sh.querySelectorAll('[data-p]').forEach((x) => x.onclick = () => { tick(false); P.value = +x.dataset.p ? x.dataset.p.replace('.', ',') : ''; if (!+x.dataset.p) F.value = ''; });
    sh.querySelector('#feOk').onclick = () => {
      const p = Math.min(50, Math.max(0, num(P.value) || 0)), f = Math.max(0, num(F.value) || 0);
      S.conv.fee = { p, f }; save(); tick(true); close(); refreshConv();
    };
    const no = sh.querySelector('#feNo'); if (no) no.onclick = () => { S.conv.fee = { p: 0, f: 0 }; save(); close(); refreshConv(); };
  });
};
$('cSwap').onclick = () => {
  tick(true);
  S.conv = { ...S.conv, b: S.conv.q, q: S.conv.b }; save();
  if (!reduced) animate($('cSwap'), { rotate: [0, 180] }, { type: 'spring', stiffness: 260, damping: 18 });
  convRate = null; refreshConv(true);
};
$('cB').onclick = () => pickCurrency('Çevrilecek para', S.conv.b, (c) => { S.conv.b = c; save(); convRate = null; refreshConv(true); });
$('cQ').onclick = () => pickCurrency('Karşılığı', S.conv.q, (c) => { S.conv.q = c; save(); convRate = null; refreshConv(true); });
$('cAmt').onclick = () => {
  openSheet('Tutar', `<div class="bigin"><input id="amtIn" inputmode="decimal" value="${String(S.conv.amt).replace('.', ',')}" /><span>${esc(code(S.conv.b))}</span></div>
    <div class="quick">${[50, 100, 500, 1000, 2000, 5000].map((v) => `<button class="opt" data-v="${v}">${fmt(v, 0)}</button>`).join('')}</div>
    <button class="btn primary wide" id="amtOk">Çevir</button>`, (sh, close) => {
    const inp = sh.querySelector('#amtIn');
    setTimeout(() => { inp.focus(); inp.select(); }, 350);
    const done = (v) => { if (isFinite(v) && v >= 0) { S.conv.amt = v; save(); refreshConv(); } close(); };
    sh.querySelectorAll('[data-v]').forEach((b) => b.onclick = () => { tick(false); done(+b.dataset.v); });
    sh.querySelector('#amtOk').onclick = () => done(num(inp.value));
    inp.addEventListener('keydown', (e) => { if (e.key === 'Enter') done(num(inp.value)); });
  });
};
const num = (s) => +String(s).replace(/\s/g, '').replace(/\.(?=\d{3}(\D|$))/g, '').replace(',', '.');

/* ---------- yenileme ---------- */
let timer = 0, busy = false;
async function refresh(force) {
  if (busy) return;
  busy = true;
  try {
    // dakikada 8 sorgu sınırı: en eski 7 kuru yenile
    const list = [...S.pairs].sort((a, b) => (Q[a.id]?.at || 0) - (Q[b.id]?.at || 0)).slice(0, 7);
    if ((S.debts || []).length && !list.some((p) => p.id === 'XAUG/TRY')) list.push({ id: 'XAUG/TRY', b: 'XAUG', q: 'TRY' });
    const res = await quotes(list);
    let any = false, open = false, ff = false;
    for (const p of list) {
      const q = res[p.id];
      if (!q) continue;
      any = true; if (q.open !== false) open = true; if (q.src === 'ff') ff = true;
      Q[p.id] = { ...q, at: Date.now() };
      const r = rows.get(p.id);
      if (r) paintRow(r, false);
      if (openPair && openPair.id === p.id) paintDetailPrice(false);
    }
    if (any) lastUpdate = Date.now();
    marketOpen = open || !any;
    statusMode = res.__auth ? 'auth' : res.__limit ? 'limit' : !any ? 'err' : !hasKey() ? 'nokey' : ff ? 'ff' : !open ? 'closed' : 'live';
    renderStatus();
    refreshConv();
    checkAlarms([...list.map((p) => p.id), ...debtQuotes()]);
    if (debts && S.debts.length) debts.paintCards(false);
    if (hold && S.hold.lots.length) hold.paintCard();
    pushWidget();
  } catch (e) {
    statusMode = 'err'; renderStatus();
  } finally { busy = false; schedule(); }
}
function schedule() {
  clearTimeout(timer);
  const mins = !marketOpen || statusMode === 'nokey' || statusMode === 'limit' ? 15 : S.every;
  timer = setTimeout(() => { if (!document.hidden) refresh(); }, mins * 60000);
}
document.addEventListener('visibilitychange', () => {
  if (!document.hidden) { if (Date.now() - lastUpdate > 55000) refresh(); pullBack(); }
});
function renderStatus() {
  const t = lastUpdate ? hm(new Date(lastUpdate)) : '';
  const m = {
    live: ['live', `Canlı piyasa · Twelve Data · ${t}`],
    closed: ['closed', `Döviz piyasası kapalı · son fiyat ${t}`],
    ff: ['ff', `Bazı kurlar resmi kurdan · ${t}`],
    nokey: ['ff', 'Resmi günlük kurlar · Twelve Data anahtarı yok'],
    limit: ['ff', 'Bugünkü sorgu hakkı doldu · resmi kurlar gösteriliyor'],
    auth: ['err', 'Twelve Data anahtarı geçersiz · ayarlardan kontrol et'],
    err: ['err', 'Bağlantı yok · son bilinen kurlar'],
  }[statusMode] || ['', 'Yükleniyor'];
  $('status').className = `status ${m[0]}`;
  $('statusTxt').textContent = m[1];
  const short = { live: `Canlı · ${t}`, closed: `Piyasa kapalı · ${t}`, ff: `Kısmen resmi kur · ${t}`, nokey: 'Resmi günlük kurlar', limit: 'Resmi kurlar (sorgu hakkı doldu)', auth: 'Anahtar geçersiz', err: 'Bağlantı yok' }[statusMode] || 'Yükleniyor';
  $('hstat').className = `hstat ${m[0]}`;
  $('hstatTxt').textContent = short;
}
$('status').onclick = () => { tick(false); refresh(true); };

/* ---------- alt pencere ---------- */
function openSheet(title, html, mount, cls = '') {
  const wrap = document.createElement('div');
  wrap.className = 'sheetwrap';
  wrap.innerHTML = `<div class="scrim"></div><div class="sheet ${cls}" role="dialog" aria-label="${esc(title)}">
    <div class="grip"></div><div class="shead"><h2>${esc(title)}</h2><button class="ib x" aria-label="Kapat">${SV(I.close, 20)}</button></div>
    <div class="sbody">${html}</div></div>`;
  document.body.appendChild(wrap);
  const sheet = wrap.querySelector('.sheet'), scrim = wrap.querySelector('.scrim');
  let closed = false;
  const close = () => {
    if (closed) return; closed = true;
    if (reduced) { wrap.remove(); return; }
    animate(scrim, { opacity: 0 }, { duration: 0.22 });
    animate(sheet, { transform: 'translateY(105%)' }, { duration: 0.28, ease: [0.4, 0, 1, 1] }).then(() => wrap.remove());
  };
  scrim.onclick = close;
  wrap.querySelector('.x').onclick = close;
  let sy = null;
  const g = wrap.querySelector('.grip');
  g.addEventListener('pointerdown', (e) => { sy = e.clientY; g.setPointerCapture(e.pointerId); });
  g.addEventListener('pointermove', (e) => { if (sy != null) sheet.style.transform = `translateY(${Math.max(0, e.clientY - sy)}px)`; });
  g.addEventListener('pointerup', (e) => { if (sy != null && e.clientY - sy > 80) close(); else sheet.style.transform = ''; sy = null; });
  if (!reduced) {
    animate(scrim, { opacity: [0, 1] }, { duration: 0.25 });
    animate(sheet, { transform: ['translateY(100%)', 'translateY(0%)'] }, { type: 'spring', stiffness: 280, damping: 30 });
  }
  mount && mount(sheet, close);
  return close;
}

/* ---------- para birimi seçici ---------- */
const POPULAR = ['EUR', 'USD', 'TRY', 'PLN', 'XAUG', 'GBP', 'CHF', 'BTC'];
function pickCurrency(title, cur, done, exclude) {
  const all = Object.keys(CURRENCIES).filter((c) => c !== exclude);
  const item = (c) => `<button class="citem ${c === cur ? 'sel' : ''}" data-c="${c}"><b>${esc(code(c))}</b><span>${esc(cname(c))}</span></button>`;
  openSheet(title, `
    <label class="search">${SV(I.search, 18)}<input id="cs" placeholder="Ara: dolar, zloti, altın, GBP" autocomplete="off" /></label>
    <div class="clist" id="cl">
      <p class="sub">Sık kullanılanlar</p>${POPULAR.filter((c) => all.includes(c)).map(item).join('')}
      <p class="sub">Tümü</p>${all.filter((c) => !POPULAR.includes(c)).map(item).join('')}
    </div>`, (sh, close) => {
    const cl = sh.querySelector('#cl'), inp = sh.querySelector('#cs');
    const tr = (s) => s.toLocaleLowerCase('tr').normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/ı/g, 'i');
    inp.addEventListener('input', () => {
      const q = tr(inp.value.trim());
      if (!q) { cl.innerHTML = `<p class="sub">Sık kullanılanlar</p>${POPULAR.filter((c) => all.includes(c)).map(item).join('')}<p class="sub">Tümü</p>${all.filter((c) => !POPULAR.includes(c)).map(item).join('')}`; return; }
      const hits = all.filter((c) => tr(c).includes(q) || tr(cname(c)).includes(q) || tr(code(c)).includes(q));
      cl.innerHTML = hits.length ? hits.map(item).join('') : '<p class="empty">Bu adla bir para birimi yok.</p>';
    });
    cl.addEventListener('click', (e) => { const b = e.target.closest('[data-c]'); if (!b) return; tick(true); close(); setTimeout(() => done(b.dataset.c), 200); });
  });
}

$('bAdd').onclick = () => {
  tick(false);
  pickCurrency('Hangi para?', null, (b) => {
    pickCurrency(`${code(b)} neyle karşılaştırılsın?`, null, (q) => {
      const id = `${b}/${q}`;
      if (!S.pairs.some((p) => p.id === id)) { S.pairs.push({ id, b, q }); save(); }
      renderBoard();
      const r = rows.get(id);
      if (r) { r.el.scrollIntoView({ behavior: 'smooth', block: 'center' }); if (!reduced) animate(r.el, { backgroundColor: ['rgba(211,174,91,0.25)', 'rgba(211,174,91,0)'] }, { duration: 1.4 }); }
      quotes([{ id, b, q }]).then((res) => { if (res[id]) { Q[id] = { ...res[id], at: Date.now() }; const rr = rows.get(id); if (rr) paintRow(rr, false); } });
    }, b);
  });
};

/* ---------- detay sayfası ---------- */
let openPair = null, chart = null, bigFlap = null, curRange = '1G', curPts = [], scrubbing = false;
function openDetail(p) {
  openPair = p;
  const d = $('detail');
  d.innerHTML = `
    <header class="dtop">
      <button class="ib" id="dBack" aria-label="Geri">${SV(I.back, 24, 2)}</button>
      <div class="dt"><b>${esc(pname(p))}</b><small>${esc(cname(p.b))} → ${esc(cname(p.q))}</small></div>
      <button class="ib" id="dBell" aria-label="Alarm kur">${SV(I.bell)}</button>
    </header>
    <div class="dprice"><span id="dBig"></span></div>
    <p class="dchg" id="dChg"></p>
    <div class="ranges" id="ranges">${RANGES.map((r) => `<button data-r="${r.id}" class="${r.id === curRange ? 'sel' : ''}">${r.id}</button>`).join('')}<i class="rind" id="rind"></i></div>
    <div class="chartwrap" id="cw"><div class="cload" id="cload">Grafik yükleniyor</div></div>
    <p class="cnote" id="cnote"></p>
    <div class="stats" id="stats"></div>
    <section class="dsec" id="dPeak"></section>
    <section class="dsec">
      <div class="dsh"><h3>Alarmlar</h3><button class="link" id="dAdd">Alarm ekle</button></div>
      <div id="dAlarms"></div>
    </section>
    <section class="dsec" id="dSendsSec"></section>`;
  d.hidden = false;
  bigFlap = new Flap($('dBig'), 10);
  const q = Q[p.id];
  if (q) bigFlap.reveal(fmt(q.v)); else bigFlap.set('-', { instant: true });
  paintDetailPrice(true);
  chart = createChart($('cw'), {
    tick: () => tick(false),
    scrub: (pt, from) => {
      scrubbing = true;
      bigFlap.set(fmt(pt.v), { instant: true });
      const base = from || curPts[0];
      if (base) { const dv = pt.v - base.v; $('dChg').innerHTML = `<span class="${dv >= 0 ? 'up' : 'down'}">${dv >= 0 ? '+' : ''}${fmt(dv, dp(pt.v))} (${pct(dv / base.v * 100)})</span> ${esc(timeLabel(pt.t, curRange, true))}`; }
    },
    scrubEnd: () => { scrubbing = false; paintDetailPrice(false, true); },
    alarmMoved: (a) => { const x = S.alarms.find((y) => y.id === a.id); if (x) { x.value = a.value; x.active = true; S.astate[a.id] = { armed: true }; save(); syncAll(); renderDetailAlarms(); toast(`Alarm ${fmt(a.value)} olarak güncellendi`); } },
  });
  chart.alarms(S.alarms.filter((a) => a.pair === p.id));
  chart.marks(S.sends.filter((s) => `${s.from}/${s.to}` === p.id).map((s) => ({ t: Date.parse(s.date) })));
  renderDetailAlarms(); renderDetailSends(); renderPeak(p);
  $('dBack').onclick = closeDetail;
  $('dBell').onclick = () => { tick(false); alarmEditor(target(p.id)); };
  $('dAdd').onclick = () => { tick(false); alarmEditor(target(p.id)); };
  $('ranges').addEventListener('click', (e) => {
    const b = e.target.closest('[data-r]'); if (!b || b.dataset.r === curRange) return;
    tick(true); curRange = b.dataset.r;
    $('ranges').querySelectorAll('button').forEach((x) => x.classList.toggle('sel', x === b));
    moveRind(true); loadChart(true);
  });
  requestAnimationFrame(() => moveRind(false));
  if (!reduced) {
    animate(d, { transform: ['translateX(100%)', 'translateX(0%)'] }, { type: 'spring', stiffness: 260, damping: 32 });
    animate($('home'), { transform: ['translateX(0%)', 'translateX(-22%)'], opacity: [1, 0.4] }, { duration: 0.35 });
  }
  history.pushState({ d: 1 }, '');
  loadChart(false);
}
function moveRind(anim) {
  const b = $('ranges')?.querySelector('.sel'), ind = $('rind');
  if (!b || !ind) return;
  const x = b.offsetLeft, w = b.offsetWidth;
  if (anim && !reduced) animate(ind, { x, width: w }, { type: 'spring', stiffness: 400, damping: 32 });
  else { ind.style.transform = `translateX(${x}px)`; ind.style.width = `${w}px`; }
}
function closeDetail(fromPop) {
  if (!openPair) return;
  openPair = null;
  const d = $('detail');
  const done = () => { d.hidden = true; d.innerHTML = ''; chart = null; };
  if (reduced) { done(); $('home').style.transform = ''; $('home').style.opacity = ''; }
  else {
    animate(d, { transform: 'translateX(100%)' }, { duration: 0.28, ease: [0.4, 0, 1, 1] }).then(done);
    animate($('home'), { transform: 'translateX(0%)', opacity: 1 }, { duration: 0.32 });
  }
  if (fromPop !== true && history.state && history.state.d) history.back();
}
window.addEventListener('popstate', () => { if (document.querySelector('.sheetwrap')) { document.querySelector('.sheetwrap .x')?.click(); history.pushState({ d: 1 }, ''); return; } if (openPair) closeDetail(true); else if (debts && debts.isOpen()) debts.closeDebt(true); else if (hold && hold.isOpen()) hold.close(true); });

function paintDetailPrice(first, restore) {
  if (!openPair || scrubbing) return;
  const q = Q[openPair.id];
  if (!q) { $('dChg').textContent = ''; return; }
  if (!first) bigFlap.set(fmt(q.v), restore ? { stagger: 12, speed: 1.6 } : {});
  const c = changeOf(q);
  $('dChg').innerHTML = c == null ? '<span class="mute">Resmi günlük kur</span>'
    : `<span class="${c >= 0 ? 'up' : 'down'}">${c >= 0 ? '+' : ''}${fmt(q.v - q.prev, dp(q.v))} (${pct(c)})</span> bugün`;
  if (chart && (curRange === '1G')) chart.live(q.v);
}

async function loadChart(morph) {
  const p = openPair; if (!p) return;
  const rid = curRange;
  $('cload').hidden = false; $('cload').textContent = 'Grafik yükleniyor';
  $('cnote').textContent = '';
  try {
    const { pts, note } = await series(p, rid);
    if (openPair !== p || curRange !== rid) return;
    $('cnote').textContent = note || '';
    if (!pts.length) {
      chart.clear();
      $('cload').textContent = note || 'Bu süre için veri bulunamadı';
      $('stats').innerHTML = '';
      return;
    }
    $('cload').hidden = true;
    curPts = pts;
    chart.set(pts, rid, { morph, pair: p });
    renderStats(pts);
  } catch (e) {
    if (openPair !== p) return;
    $('cload').textContent = e && e.limit ? 'Bugünkü sorgu hakkı doldu. Uzun süreli grafikler çalışmaya devam ediyor.' : 'Grafik alınamadı. İnternet bağlantını kontrol et.';
  }
}
function renderStats(pts) {
  let hi = pts[0], lo = pts[0];
  for (const x of pts) { if (x.v > hi.v) hi = x; if (x.v < lo.v) lo = x; }
  const a = pts[0], b = pts[pts.length - 1], d = b.v - a.v;
  const r = RANGES.find((x) => x.id === curRange);
  $('stats').innerHTML = `
    <div><span>Başlangıç</span><b>${fmt(a.v)}</b></div>
    <div><span>En yüksek</span><b>${fmt(hi.v)}</b></div>
    <div><span>En düşük</span><b>${fmt(lo.v)}</b></div>
    <div><span>${esc(r.label)} değişim</span><b class="${d >= 0 ? 'up' : 'down'}">${pct(d / a.v * 100)}</b></div>`;
}

/* ---------- gönderim zamanı: son 30 günün aralığı ---------- */
async function renderPeak(p) {
  const box = $('dPeak'); if (!box) return;
  let pts = [];
  try { pts = (await series(p, '1A')).pts; } catch { pts = []; }
  if (openPair !== p || !box.isConnected) return;
  const cur = Q[p.id] ? Q[p.id].v : pts.length ? pts[pts.length - 1].v : null;
  if (pts.length < 5 || cur == null) { box.innerHTML = ''; return; }
  let lo = Infinity, hi = -Infinity;
  for (const x of pts) { lo = Math.min(lo, x.v); hi = Math.max(hi, x.v); }
  lo = Math.min(lo, cur); hi = Math.max(hi, cur);
  const pos = hi > lo ? (cur - lo) / (hi - lo) : 1, gap = (hi - cur) / hi * 100;
  const verdict = pos >= 0.97 ? ['good', 'Kur son 30 günün zirvesinde. Göndermek için iyi bir an.']
    : pos >= 0.8 ? ['good', `Zirveye %${gap.toLocaleString('tr-TR', { maximumFractionDigits: 2, minimumFractionDigits: 2 })} uzak. Göndermek için iyi sayılır.`]
    : pos >= 0.45 ? ['mid', `Ayın ortalarında. Zirveye %${gap.toLocaleString('tr-TR', { maximumFractionDigits: 2, minimumFractionDigits: 2 })} uzak.`]
    : ['low', 'Kur ayın düşük tarafında. Acelen yoksa beklemek daha iyi olabilir.'];
  const on = !!S.peaks[p.id];
  box.innerHTML = `
    <div class="dsh"><h3>Gönderim zamanı</h3><small class="dshs">Son 30 gün</small></div>
    <div class="ruler ${verdict[0]}">
      <div class="rtrack"><i class="rmark" style="left:${(pos * 100).toFixed(1)}%"><b>${fmt(cur)}</b></i></div>
      <div class="rlab"><span>${fmt(lo)}<small>en düşük</small></span><span>${fmt(hi)}<small>en yüksek</small></span></div>
    </div>
    <p class="rtxt">${esc(verdict[1])}</p>
    <label class="swrow switch"><span>Zirve uyarısı<small>${esc(code(p.b))} ile ${esc(code(p.q))} alırken kur son 30 günün en yükseğini geçince haber ver</small></span><input type="checkbox" id="pkOn" ${on ? 'checked' : ''}/><i></i></label>`;
  if (!reduced) animate(box.querySelector('.rmark'), { left: ['0%', `${(pos * 100).toFixed(1)}%`] }, { type: 'spring', stiffness: 140, damping: 20 });
  // uçlarda etiket ekran dışına taşmasın
  { const lb = box.querySelector('.rmark b'); if (pos > 0.8) { lb.style.left = 'auto'; lb.style.right = '-6px'; lb.style.transform = 'none'; } else if (pos < 0.2) { lb.style.left = '-6px'; lb.style.transform = 'none'; } }
  if (on) { S.peaks[p.id] = { hi, at: Date.now() }; save(); syncAll(); }
  box.querySelector('#pkOn').onchange = async (e) => {
    tick(false);
    if (e.target.checked) { S.peaks[p.id] = { hi, at: Date.now() }; await askPermission(); toast(`${pname(p)} ${fmt(hi)} üstüne çıkınca haber vereceğim`); }
    else delete S.peaks[p.id];
    save(); syncAll();
  };
}

/* ---------- alarmlar ---------- */
// alarm hedefi: bir kur ya da bir altın borcu ("debt:<id>")
function target(id) {
  if (id.startsWith('debt:')) {
    const d = (S.debts || []).find((x) => `debt:${x.id}` === id);
    return { id, debt: d, label: d ? (d.who || 'Altın borcu') : 'Silinmiş borç', unit: 'TL' };
  }
  const p = S.pairs.find((x) => x.id === id) || { id, b: id.split('/')[0], q: id.split('/')[1] };
  return { id, pair: p, label: pname(p), unit: code(p.q) };
}
const vfmt = (t, v) => (t.debt ? fmt(v, 0) : fmt(v));
function alarmText(a) {
  const t = target(a.pair), v = vfmt(t, a.value), u = t.debt ? ' TL' : '';
  if (a.type === 'up') return `${v}${u} üstüne çıkınca`;
  if (a.type === 'down') return `${v}${u} altına inince`;
  if (a.type === 'near') return `${v}${u} seviyesine gelince`;
  return `Bir günde %${String(a.value).replace('.', ',')} değişince`;
}
const AICO = { up: '▲', down: '▼', near: '◆', chg: '±' };
function renderDetailAlarms() {
  const box = $('dAlarms'); if (!box || !openPair) return;
  const list = S.alarms.filter((a) => a.pair === openPair.id);
  box.innerHTML = list.length ? list.map(alarmRow).join('') : '<p class="empty">Bu kur için alarm yok. Grafikteki alarm çizgilerini sürükleyerek de değiştirebilirsin.</p>';
  bindAlarmRows(box);
  chart && chart.alarms(list);
}
function alarmsInto(box, id, empty) {
  const list = S.alarms.filter((a) => a.pair === id);
  box.innerHTML = list.length ? list.map(alarmRow).join('') : `<p class="empty">${empty}</p>`;
  bindAlarmRows(box);
  return list;
}
function alarmRow(a) {
  const t = target(a.pair);
  return `<div class="arow ${a.active ? '' : 'off'}" data-id="${a.id}">
    <span class="aico ${a.type}">${AICO[a.type] || '•'}</span>
    <div class="atx"><b>${esc(alarmText(a))}</b><small>${esc(t.label)} · ${a.repeat ? 'her seferinde' : 'bir kez'}</small></div>
    <label class="sw"><input type="checkbox" ${a.active ? 'checked' : ''}/><i></i></label>
    <button class="ib sm del" aria-label="Sil">${SV(I.trash, 18)}</button>
  </div>`;
}
function afterAlarmChange() {
  save(); syncAll(); renderBell();
  if (openPair) renderDetailAlarms();
  if (typeof debts !== 'undefined' && debts.isOpen()) debts.refreshAlarms();
  const lb = document.getElementById('allAlarms'); if (lb) renderAllAlarms(lb);
}
function bindAlarmRows(box) {
  box.querySelectorAll('.arow').forEach((el) => {
    const a = S.alarms.find((x) => x.id === el.dataset.id);
    el.querySelector('input').onchange = (e) => { a.active = e.target.checked; S.astate[a.id] = { armed: true }; tick(false); el.classList.toggle('off', !a.active); afterAlarmChange(); };
    el.querySelector('.del').onclick = () => {
      tick(true);
      const go = () => { S.alarms = S.alarms.filter((x) => x !== a); delete S.astate[a.id]; afterAlarmChange(); };
      if (reduced) go(); else animate(el, { opacity: 0, transform: 'translateX(50px)' }, { duration: 0.22 }).then(go);
    };
    el.querySelector('.atx').onclick = () => {
      const t = target(a.pair);
      const inSheet = !!el.closest('.sheet');
      if (t.debt) { if (inSheet) { document.querySelector('.sheetwrap .x')?.click(); setTimeout(() => debts.open(t.debt), 260); } return; }
      const p = S.pairs.find((x) => x.id === a.pair);
      if (p && inSheet) { document.querySelector('.sheetwrap .x')?.click(); setTimeout(() => openDetail(p), 260); }
    };
  });
}

function alarmEditor(t, existing) {
  if (!t.id) t = target(t);
  const q = Q[t.id], cur = q ? q.v : null;
  const types = t.debt ? [['up', 'Üstüne çıkınca'], ['down', 'Altına inince'], ['near', 'Bu rakama gelince']]
    : [['up', 'Üstüne çıkınca'], ['down', 'Altına inince'], ['near', 'Bu fiyata gelince'], ['chg', 'Günlük değişim']];
  const a = existing ? { ...existing } : { id: uid(), pair: t.id, type: 'up', value: cur ? +(cur * 1.01).toPrecision(t.debt ? 4 : 5) : 1, repeat: false, active: true };
  const what = t.debt ? 'Borcun bugünkü karşılığı' : 'Şu an';
  openSheet(`${t.label} alarmı`, `
    <p class="lead">${cur ? `${what}: <b>${vfmt(t, cur)}${t.debt ? ' TL' : ''}</b>` : 'Güncel değer henüz alınamadı.'}</p>
    <div class="${t.debt ? 'seg3' : 'seg4 tall'}" id="aType">${types.map(([k, l]) => `<button data-t="${k}">${l}</button>`).join('')}</div>
    <div class="valrow">
      <button class="step" data-s="-1" aria-label="Azalt">−</button>
      <div class="valbox"><input id="aVal" inputmode="decimal" /><span id="aUnit"></span></div>
      <button class="step" data-s="1" aria-label="Artır">+</button>
    </div>
    <p class="hint" id="aHint"></p>
    <label class="swrow switch"><span>Her seferinde haber ver<small>Kapalıysa ilk seferde haber verir ve alarm kapanır</small></span><input type="checkbox" id="aRep" ${a.repeat ? 'checked' : ''}/><i></i></label>
    <button class="btn primary wide" id="aSave">${existing ? 'Alarmı güncelle' : 'Alarmı kur'}</button>
    <p class="fine">Uygulama açıkken her yenilemede, kapalıyken yaklaşık 15 dakikada bir kontrol edilir.</p>`, (sh, close) => {
    const inp = sh.querySelector('#aVal');
    const paintType = () => {
      sh.querySelectorAll('#aType button').forEach((b) => b.classList.toggle('sel', b.dataset.t === a.type));
      sh.querySelector('#aUnit').textContent = a.type === 'chg' ? '%' : t.unit;
      inp.value = a.type === 'chg' ? String(a.value).replace('.', ',') : vfmt(t, a.value);
      hint();
    };
    const hint = () => {
      const v = a.value, name = t.debt ? 'Borç' : 'Kur';
      let h = '';
      if (a.type !== 'chg' && cur) {
        const d = (v - cur) / cur * 100; h = `Şu ankinden ${pct(d)} uzakta`;
        if (a.type === 'up' && v <= cur) h = `${name} zaten bu değerin üstünde, hemen haber verir`;
        if (a.type === 'down' && v >= cur) h = `${name} zaten bu değerin altında, hemen haber verir`;
        if (a.type === 'near') h = `${pct(d)} uzakta. Bu değere %0,5 yaklaşınca ya da üstünden geçince haber verir`;
      }
      if (a.type === 'chg') h = 'Önceki kapanışa göre yükseliş ya da düşüş bu oranı geçince';
      sh.querySelector('#aHint').textContent = h;
    };
    sh.querySelector('#aType').onclick = (e) => {
      const b = e.target.closest('[data-t]'); if (!b) return; tick(false);
      const was = a.type; a.type = b.dataset.t;
      if (a.type === 'chg' && was !== 'chg') a.value = 1;
      if (a.type !== 'chg' && was === 'chg') a.value = cur ? +(cur * (a.type === 'down' ? 0.99 : 1.01)).toPrecision(5) : 1;
      paintType();
    };
    sh.querySelectorAll('.step').forEach((b) => {
      let rep = 0;
      const go = () => {
        const sgn = +b.dataset.s;
        if (a.type === 'chg') a.value = Math.max(0.1, Math.round((a.value + sgn * 0.1) * 10) / 10);
        else if (t.debt) { const stepv = a.value >= 100000 ? 1000 : 100; a.value = Math.max(0, Math.round((a.value + sgn * stepv) / stepv) * stepv); }
        else { const stepv = Math.pow(10, -dp(a.value)) * (a.value > 1000 ? 10 : 50); a.value = Math.max(0, +(a.value + sgn * stepv).toFixed(dp(a.value))); }
        tick(false); paintType();
      };
      b.addEventListener('pointerdown', () => { go(); rep = setTimeout(function r() { go(); rep = setTimeout(r, 70); }, 380); });
      ['pointerup', 'pointerleave', 'pointercancel'].forEach((ev) => b.addEventListener(ev, () => clearTimeout(rep)));
    });
    inp.addEventListener('change', () => { const v = num(inp.value); if (isFinite(v) && v > 0) a.value = v; paintType(); });
    sh.querySelector('#aRep').onchange = (e) => { a.repeat = e.target.checked; tick(false); };
    sh.querySelector('#aSave').onclick = async () => {
      const v = num(inp.value); if (isFinite(v) && v > 0) a.value = v;
      a.active = true;
      S.alarms = existing ? S.alarms.map((x) => (x.id === a.id ? a : x)) : [...S.alarms, a];
      S.astate[a.id] = { armed: true };
      tick(true); close();
      await askPermission();
      afterAlarmChange();
      toast('Alarm kuruldu');
      checkAlarms([t.id]);
    };
    paintType();
  });
}

// borçların güncel TL karşılığını alarm kontrolü için hazırla
function debtQuotes() {
  const g = Q['XAUG/TRY'];
  const ids = [];
  if (!g) return ids;
  for (const d of S.debts || []) {
    const has = debtLeft(d) * premOf(d);
    Q[`debt:${d.id}`] = { v: has * g.v, prev: g.prev ? has * g.prev : null, at: g.at };
    ids.push(`debt:${d.id}`);
  }
  return ids;
}

function checkAlarms(ids) {
  for (const a of S.alarms) {
    if (!a.active || !ids.includes(a.pair)) continue;
    const q = Q[a.pair]; if (!q) continue;
    const st = S.astate[a.id] || (S.astate[a.id] = { armed: true });
    const t = target(a.pair), name = t.label, v = vfmt(t, a.value), cv = vfmt(t, q.v), u = t.debt ? ' TL' : '';
    let hit = false, msg = '', away = true;
    if (a.type === 'up' && q.v >= a.value) { hit = true; msg = t.debt ? `${name}: altın borcun ${v} TL'yi geçti, şimdi ${cv} TL` : `${name} ${v} üstüne çıktı: ${cv}`; }
    if (a.type === 'down' && q.v <= a.value) { hit = true; msg = t.debt ? `${name}: altın borcun ${v} TL'nin altına indi, şimdi ${cv} TL` : `${name} ${v} altına indi: ${cv}`; }
    if (a.type === 'near') {
      const side = Math.sign(q.v - a.value), dist = Math.abs(q.v - a.value) / a.value;
      const crossed = st.side != null && side !== 0 && side !== st.side;
      if (dist <= 0.005 || crossed) { hit = true; msg = t.debt ? `${name}: altın borcun ${v} TL seviyesine geldi, şimdi ${cv} TL` : `${name} ${v} seviyesine geldi: ${cv}`; }
      away = dist > 0.01;
      if (side !== 0) st.side = side;
    }
    if (a.type === 'chg') { const c = changeOf(q); if (c != null && Math.abs(c) >= a.value) { hit = true; msg = `${name} bugün ${pct(c)}: ${cv}${u}`; } }
    if (hit && st.armed) {
      st.armed = false; st.firedAt = Date.now();
      if (!a.repeat) a.active = false;
      notify(t.debt ? 'Altın borcu alarmı' : 'Kur alarmı', msg, a.pair);
      showBanner(msg, a.pair);
    } else if (!hit && a.repeat && (a.type !== 'near' || away)) st.armed = true;
  }
  save(); syncAll(); renderBell();
  if (openPair) renderDetailAlarms();
}

function renderBell() {
  const n = S.alarms.filter((a) => a.active).length;
  $('aCount').textContent = n || '';
  $('aCount').hidden = !n;
}
function renderAllAlarms(box) {
  box.innerHTML = S.alarms.length ? S.alarms.map(alarmRow).join('') : '<p class="empty">Henüz alarm yok. Bir kura dokunup "Alarm ekle"ye bas.</p>';
  bindAlarmRows(box);
}
$('bAlarms').onclick = () => { tick(false); openSheet('Alarmlar', '<div id="allAlarms"></div>', (sh) => renderAllAlarms(sh.querySelector('#allAlarms'))); };

// alarm bildirimi: tabela gibi yukarıdan inen şerit
let bannerT = 0;
function showBanner(msg, pairId) {
  const b = $('banner');
  b.innerHTML = `<span class="bico">${SV(I.bell, 20)}</span><span class="btx">${esc(msg)}</span>`;
  b.hidden = false;
  b.onclick = () => { b.hidden = true; const t = target(pairId); if (t.debt) debts.open(t.debt); else if (S.pairs.some((x) => x.id === pairId)) openDetail(t.pair); };
  tick(true);
  if (!reduced) animate(b, { transform: ['translateY(-120%)', 'translateY(0%)'] }, { type: 'spring', stiffness: 300, damping: 24 });
  clearTimeout(bannerT);
  bannerT = setTimeout(() => { if (reduced) b.hidden = true; else animate(b, { transform: 'translateY(-130%)' }, { duration: 0.3 }).then(() => { b.hidden = true; }); }, 6000);
}

/* ---------- arka plan eşitleme ---------- */
let syncT = 0, widgetData = null, sumReset = false;
function syncAll() {
  clearTimeout(syncT);
  syncT = setTimeout(() => {
    const pairs = {};
    const add = (id) => {
      const p = S.pairs.find((x) => x.id === id) || { b: id.split('/')[0], q: id.split('/')[1] };
      pairs[id] = { b: p.b, q: p.q, cross: isCross(p) };
    };
    S.alarms.forEach((a) => {
      if (a.pair.startsWith('debt:')) { const t = target(a.pair); if (t.debt) pairs[a.pair] = { debt: true, has: debtLeft(t.debt) * premOf(t.debt), name: t.label }; }
      else add(a.pair);
    });
    const top = S.pairs.slice(0, 6).map((p) => p.id), sp = S.pairs.slice(0, 4).map((p) => p.id);
    top.forEach(add); sp.forEach(add);
    const mini = miniId(); if (mini) add(mini);
    const peaks = {};
    for (const [id, v] of Object.entries(S.peaks || {})) { if (v && v.hi) { add(id); peaks[id] = v; } }
    // haftalık rapor: birikimlerin para birimine göre net miktarı
    const amts = {};
    for (const l of (S.hold && S.hold.lots) || []) amts[l.cur] = (amts[l.cur] || 0) + (l.kind === 'sell' ? -l.amt : l.amt);
    for (const k of Object.keys(amts)) if (amts[k] <= 1e-9) delete amts[k];
    const b = budget();
    const cfg = {
      key: S.key, pairs, alarms: S.alarms, used: b.n, usedDay: b.day, tzOff: new Date().getTimezoneOffset(),
      widget: top, summary: { ...S.summary, pairs: sp },
      debts: (S.debts || []).map((d) => ({ has: debtLeft(d) * premOf(d), raw: debtLeft(d) })).filter((d) => d.raw > 0.005),
      mini, peaks,
      weekly: { on: !!S.weekly.on, pairs: sp, hold: { base: (S.hold && S.hold.base) || 'TRY', amts } },
    };
    const extra = {};
    if (widgetData) { extra.widget = widgetData; widgetData = null; }
    if (sumReset) { extra.resetSummary = true; sumReset = false; }
    syncRunner(cfg, S.astate, extra);
    planReminders();
  }, 400);
}
const miniId = () => (S.mini && S.pairs.some((p) => p.id === S.mini) ? S.mini : S.pairs[0] ? S.pairs[0].id : '');
// altın borcu planları: her ay ödeme günü hatırlatıcısı
async function planReminders() {
  const list = (S.debts || []).filter((d) => d.plan && d.plan.remind && debtLeft(d) > 0.005)
    .map((d) => ({ day: d.plan.day, pair: `debt:${d.id}`, body: `${d.who || 'Altın borcu'}: bu ay ${amountTxt(d.plan.qty, d.plan.unit, d.plan.karat)} ödeme günün. Bugünkü tutarını görmek için dokun.` }));
  const sig = JSON.stringify(list);
  if (sig === S.planSig) return;
  const ids = await schedulePlans(list, S.planIds || []);
  S.planSig = sig; S.planIds = ids; save();
}
// tabeladaki ilk üç kuru ana ekran widget'ı için hazırla
function pushWidget() {
  const rowsW = [];
  for (const p of S.pairs.slice(0, 6)) {
    const q = Q[p.id]; if (!q) continue;
    const c = changeOf(q);
    rowsW.push({ n: pname(p).toLocaleUpperCase('tr'), v: fmt(q.v), c: c == null ? '' : pct(c), d: c == null ? 0 : c > 0.05 ? 1 : c < -0.05 ? -1 : 0 });
  }
  if (!rowsW.length) return;
  widgetData = { at: hm(new Date()), rows: rowsW };
  const mp = S.pairs.find((p) => p.id === miniId()), mq = mp && Q[mp.id];
  if (mq) { const c = changeOf(mq); widgetData.mini = { n: pname(mp).toLocaleUpperCase('tr'), v: fmt(mq.v), c: c == null ? '' : pct(c), d: c == null ? 0 : c > 0.05 ? 1 : c < -0.05 ? -1 : 0 }; }
  const has = (S.debts || []).reduce((t, d) => t + debtLeft(d), 0), hasP = (S.debts || []).reduce((t, d) => t + debtLeft(d) * premOf(d), 0), g = Q['XAUG/TRY'];
  if (has > 0.005 && g) {
    const c = changeOf(g);
    widgetData.debt = { v: `${fmt(hasP * g.v, 0)} TL`, s: `${has.toLocaleString('tr-TR', { maximumFractionDigits: 2 })} gr has altın · kuyumcu fiyatı`, c: c == null ? '' : pct(c), d: c == null ? 0 : c > 0.05 ? -1 : c < -0.05 ? 1 : 0 };
  }
  syncAll();
}
async function pullBack() {
  const r = await pullRunner();
  if (!r || !r.state) return;
  let changed = false;
  for (const a of S.alarms) {
    const st = r.state[a.id];
    if (!st) continue;
    const mine = S.astate[a.id] || {};
    if ((st.firedAt || 0) > (mine.firedAt || 0)) { S.astate[a.id] = { ...st, done: false }; changed = true; if (st.done && a.active) a.active = false; }
  }
  if (r.rb && r.rb.day === budget().day) {
    try { const b = budget(); if (r.rb.n > b.n) { b.n = r.rb.n; localStorage.setItem('kur.budget', JSON.stringify(b)); } } catch { /* yok */ }
  }
  if (changed) { save(); renderBell(); if (openPair) renderDetailAlarms(); }
}

/* ---------- gönderim hesabı ---------- */
function renderDetailSends() {
  const sec = $('dSendsSec'); if (!sec || !openPair) return;
  const list = S.sends.filter((s) => `${s.from}/${s.to}` === openPair.id);
  if (!list.length) { sec.innerHTML = ''; return; }
  sec.innerHTML = `<div class="dsh"><h3>Gönderimlerin</h3></div>${list.slice(0, 6).map(sendRow).join('')}`;
}
function sendRow(s) {
  const loss = s.mkt ? (s.amount * s.mkt - s.recv) / (s.amount * s.mkt) * 100 : null;
  const d = new Date(s.date);
  return `<div class="srow"><div><b>${fmt(s.amount, 2)} ${esc(code(s.from))} → ${fmt(s.recv, 2)} ${esc(code(s.to))}</b><small>${d.getDate()} ${['Oca', 'Şub', 'Mar', 'Nis', 'May', 'Haz', 'Tem', 'Ağu', 'Eyl', 'Eki', 'Kas', 'Ara'][d.getMonth()]} ${d.getFullYear()} · kur ${fmt(s.recv / s.amount)}</small></div>${loss != null ? `<span class="${loss > 0 ? 'down' : 'up'}">${loss > 0 ? '−' : '+'}%${Math.abs(loss).toLocaleString('tr-TR', { maximumFractionDigits: 2, minimumFractionDigits: 2 })}</span>` : ''}</div>`;
}
$('bSend').onclick = () => {
  tick(false);
  const st = { from: 'EUR', to: 'TRY', amount: '', fee: '', recv: '', date: new Date().toISOString().slice(0, 10) };
  let mkt = null;
  openSheet('Gönderim hesabı', `
    <p class="lead">Bankanın ya da gönderim servisinin sana uyguladığı kuru, piyasa kuruyla karşılaştır.</p>
    <div class="form">
      <label>Gönderdiğin<div class="fin"><input id="sAmt" inputmode="decimal" placeholder="1000"/><button class="cur sm" id="sFrom">EUR</button></div></label>
      <label>Kesinti / ücret<div class="fin"><input id="sFee" inputmode="decimal" placeholder="0"/><span class="unit" id="sFeeU">EUR</span></div></label>
      <label>Karşıya geçen<div class="fin"><input id="sRecv" inputmode="decimal" placeholder="Hesaba yatan tutar"/><button class="cur sm" id="sTo">TRY</button></div></label>
      <label>Tarih<div class="fin"><input id="sDate" type="date" value="${st.date}"/></div></label>
    </div>
    <div class="sres" id="sRes"><p class="empty">Tutarları yazınca hesap burada çıkar.</p></div>
    <button class="btn primary wide" id="sSave" disabled>Gönderimi kaydet</button>
    ${S.sends.length ? `<h3 class="sub">Geçmiş gönderimler</h3><div id="sList">${S.sends.slice(0, 20).map(sendRow).join('')}</div>` : ''}`, (sh, close) => {
    const getM = async () => {
      mkt = null;
      const k = `${st.from}/${st.to}`;
      if (Q[k]) mkt = Q[k].v;
      else { try { const r = await quotes([{ id: 'm', b: st.from, q: st.to }]); mkt = r.m ? r.m.v : null; } catch { mkt = null; } }
      calc();
    };
    const calc = () => {
      const amt = num(sh.querySelector('#sAmt').value), fee = num(sh.querySelector('#sFee').value) || 0, recv = num(sh.querySelector('#sRecv').value);
      const box = sh.querySelector('#sRes'), save = sh.querySelector('#sSave');
      if (!(amt > 0)) { box.innerHTML = '<p class="empty">Tutarları yazınca hesap burada çıkar.</p>'; save.disabled = true; return; }
      const f = code(st.from), t = code(st.to);
      let h = '';
      if (mkt) h += `<div><span>Piyasa kuru</span><b>${fmt(mkt)}</b></div><div><span>Piyasa kuruyla</span><b>${fmt(amt * mkt, 2)} ${esc(t)}</b></div>`;
      if (recv > 0) {
        const eff = recv / amt;
        h += `<div><span>Sana uygulanan kur</span><b>${fmt(eff)}</b></div>`;
        if (fee) h += `<div><span>Ücret hariç kur</span><b>${fmt(recv / (amt - fee))}</b></div>`;
        if (mkt) {
          const lost = amt * mkt - recv, lp = lost / (amt * mkt) * 100;
          h += `<div class="big ${lost > 0 ? 'down' : 'up'}"><span>${lost > 0 ? 'Kaybın' : 'Kazancın'}</span><b>${fmt(Math.abs(lost), 2)} ${esc(t)} <small>%${Math.abs(lp).toLocaleString('tr-TR', { maximumFractionDigits: 2, minimumFractionDigits: 2 })}</small></b></div>`;
        }
      } else if (mkt) {
        h += `<div class="big"><span>Ücret düşülünce yaklaşık</span><b>${fmt((amt - fee) * mkt, 2)} ${esc(t)}</b></div>`;
      }
      box.innerHTML = h || `<p class="empty">${esc(f)}/${esc(t)} kuru alınamadı.</p>`;
      save.disabled = !(recv > 0);
    };
    ['#sAmt', '#sFee', '#sRecv'].forEach((s) => sh.querySelector(s).addEventListener('input', calc));
    sh.querySelector('#sDate').onchange = (e) => { st.date = e.target.value; };
    sh.querySelector('#sFrom').onclick = () => pickCurrency('Gönderilen para', st.from, (c) => { st.from = c; sh.querySelector('#sFrom').textContent = code(c); sh.querySelector('#sFeeU').textContent = code(c); getM(); });
    sh.querySelector('#sTo').onclick = () => pickCurrency('Karşıya geçen para', st.to, (c) => { st.to = c; sh.querySelector('#sTo').textContent = code(c); getM(); });
    sh.querySelector('#sSave').onclick = () => {
      const amt = num(sh.querySelector('#sAmt').value), fee = num(sh.querySelector('#sFee').value) || 0, recv = num(sh.querySelector('#sRecv').value);
      S.sends = [{ id: uid(), date: st.date, from: st.from, to: st.to, amount: amt, fee, recv, mkt }, ...S.sends].slice(0, 200);
      if (!S.pairs.some((p) => p.id === `${st.from}/${st.to}`)) { /* tabelaya eklemiyoruz */ }
      save(); tick(true); toast('Gönderim kaydedildi'); close();
    };
    getM();
  });
};

/* ---------- ayarlar ---------- */
$('bSettings').onclick = () => { tick(false); openSettings(); };
function openSettings(first) {
  const b = budget();
  openSheet(first ? 'Canlı kurlar' : 'Ayarlar', `
    ${first ? '<p class="lead">Dakikada bir güncellenen gerçek piyasa kurları için ücretsiz bir Twelve Data anahtarı gerekiyor. Anahtar olmadan da resmi günlük kurlarla çalışır.</p>' : ''}
    <section class="setsec">
      <h3 class="sub">Twelve Data anahtarı</h3>
      <ol class="steps">
        <li><a href="https://twelvedata.com/register" target="_blank" rel="noopener">twelvedata.com/register</a> adresinden ücretsiz üye ol.</li>
        <li>Hesabındaki <b>API Keys</b> bölümünden anahtarı kopyala.</li>
        <li>Buraya yapıştırıp kaydet.</li>
      </ol>
      <div class="keyrow"><input id="kIn" type="password" autocomplete="off" spellcheck="false" placeholder="Anahtarı yapıştır" value="${esc(S.key)}"/><button class="ib sm" id="kShow" aria-label="Anahtarı göster">${SV('<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>', 20)}</button></div>
      <p class="kmsg" id="kMsg">${S.key ? 'Anahtar kayıtlı.' : 'Anahtar yok: resmi günlük kurlar kullanılıyor.'}</p>
      <div class="krow"><button class="btn primary" id="kSave">Kaydet ve dene</button>${S.key ? '<button class="btn ghost" id="kDel">Anahtarı sil</button>' : ''}</div>
    </section>
    ${first ? '<button class="btn link wide" id="kSkip">Şimdilik anahtarsız devam et</button>' : `
    <section class="setsec">
      <h3 class="sub">Bugünkü sorgu hakkı</h3>
      <div class="meter"><i style="width:${Math.min(100, b.n / DAILY * 100).toFixed(1)}%"></i></div>
      <p class="fine">${b.n} / ${DAILY} kullanıldı. Her gün Türkiye saatiyle 03:00'te sıfırlanır. Dolunca resmi kurlar gösterilir.</p>
      <h3 class="sub">Görünüm</h3>
      <div class="opts">${[['pro', 'Sade'], ['spot', 'Spotify'], ['airport', 'Havalimanı'], ['tabela', 'Büro tabelası']].map(([k, l]) => `<button class="opt ${S.theme === k ? 'sel' : ''}" data-th="${k}">${l}</button>`).join('')}</div>
      <h3 class="sub">Sabah özeti</h3>
      <label class="swrow switch"><span>Her sabah günün kurlarını bildir<small>Tabeladaki ilk dört kur ve altın borcun</small></span><input type="checkbox" id="oSum" ${S.summary.on ? 'checked' : ''}/><i></i></label>
      <div class="fin timein"><span>Saat</span><input id="oSumT" type="time" value="${pad(S.summary.h)}:${pad(S.summary.m)}"/></div>
      <h3 class="sub">Haftalık rapor</h3>
      <label class="swrow switch"><span>Her pazar 18:00'de haftayı özetle<small>Altın borcun ve birikimin bu hafta ne kadar değişti, kurlar ne yaptı</small></span><input type="checkbox" id="oWeek" ${S.weekly.on ? 'checked' : ''}/><i></i></label>
      <h3 class="sub">Güvenlik</h3>
      <label class="swrow switch"><span>Parmak izi kilidi<small>Uygulama açılırken parmak izi ya da ekran kilidi sorulur</small></span><input type="checkbox" id="oLock" ${S.lock ? 'checked' : ''}/><i></i></label>
      <h3 class="sub">Küçük widget</h3>
      <button class="selrow" id="oMini"><span>Gösterilecek kur</span><b>${esc((S.pairs.find((p) => p.id === miniId()) && pname(S.pairs.find((p) => p.id === miniId()))) || '-')}</b></button>
      <p class="fine">Ana ekrana Kur widget'larından küçük olanı ekle. Altın borcu widget'ı kalan borcunu TL olarak gösterir.</p>
      <h3 class="sub">Yenileme sıklığı</h3>
      <div class="opts">${[1, 2, 5].map((m) => `<button class="opt ${S.every === m ? 'sel' : ''}" data-e="${m}">${m} dakika</button>`).join('')}</div>
      <label class="swrow switch"><span>Titreşim</span><input type="checkbox" id="oHap" ${S.haptic ? 'checked' : ''}/><i></i></label>
    </section>
    <section class="setsec">
      <h3 class="sub">Yedek</h3>
      <p class="fine">Kurların, alarmların, altın borçların, ödemeler, birikimlerin, gönderimler ve bütün ayarlar tek dosyada. Telefon değişirse ya da uygulama silinirse bu dosyayla hepsi geri gelir.${S.lastBackup ? `<br>Son yedek: ${new Date(S.lastBackup).toLocaleString('tr-TR', { day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' })}` : ''}</p>
      <div class="krow"><button class="btn primary" id="bkSave">Yedeği kaydet</button><button class="btn ghost" id="bkLoad">Yedekten geri yükle</button></div>
      <input type="file" id="bkFile" accept=".json,application/json,text/plain,*/*" hidden/>
      <p class="fine">Uygulama her açılışta Belgeler/Kur klasörüne otomatik yedek de alır. Dosyayı Drive'a ya da kendine WhatsApp ile gönderirsen telefon sıfırlansa bile kaybolmaz. Dosyada Twelve Data anahtarın da var, başkasıyla paylaşma.</p>
    </section>
    <section class="setsec">
      <h3 class="sub">Kaynaklar</h3>
      <p class="fine"><b>Twelve Data:</b> dakikalık döviz piyasası fiyatı ve gün içi grafikler.<br><b>Frankfurter:</b> merkez bankalarının resmi günlük kurları ve uzun geçmiş.<br><b>Binance:</b> altın ve kripto fiyatı. Gram altın, ons fiyatından hesaplanır.<br>Bankaların ve döviz bürolarının alış-satış kurları biraz farklı olabilir.</p>
    </section>`}`, (sh, close) => {
    const inp = sh.querySelector('#kIn'), msg = sh.querySelector('#kMsg');
    sh.querySelector('#kShow').onclick = () => { inp.type = inp.type === 'password' ? 'text' : 'password'; };
    sh.querySelector('#kSave').onclick = async () => {
      const k = inp.value.trim();
      if (!k) { msg.textContent = 'Önce anahtarı yapıştır.'; return; }
      msg.textContent = 'Deneniyor…'; msg.className = 'kmsg';
      try {
        await testKey(k);
        S.key = k; S.seen = true; setKey(k); save(); syncAll();
        msg.textContent = 'Anahtar çalışıyor. Canlı kurlar açıldı.'; msg.className = 'kmsg ok'; tick(true);
        setTimeout(() => { close(); refresh(true); }, 700);
      } catch (e) {
        msg.textContent = `Olmadı: ${e.message || 'anahtar doğrulanamadı'}`; msg.className = 'kmsg bad';
      }
    };
    const del = sh.querySelector('#kDel');
    if (del) del.onclick = () => { S.key = ''; setKey(''); save(); syncAll(); close(); refresh(true); toast('Anahtar silindi'); };
    const skip = sh.querySelector('#kSkip');
    if (skip) skip.onclick = () => { S.seen = true; save(); close(); };
    sh.querySelectorAll('[data-e]').forEach((x) => x.onclick = () => { S.every = +x.dataset.e; save(); tick(false); sh.querySelectorAll('[data-e]').forEach((y) => y.classList.toggle('sel', y === x)); schedule(); });
    sh.querySelectorAll('[data-th]').forEach((x) => x.onclick = () => {
      S.theme = x.dataset.th; save(); tick(true); applyTheme();
      sh.querySelectorAll('[data-th]').forEach((y) => y.classList.toggle('sel', y === x));
      for (const r of rows.values()) { r.lab.reveal(pname(r.p).toLocaleUpperCase('tr')); if (Q[r.p.id]) paintRow(r, true); }
      for (const r of rows.values()) drawSpark(r);
    });
    const sm = sh.querySelector('#oSum'), st = sh.querySelector('#oSumT');
    if (sm) sm.onchange = async (e) => { S.summary.on = e.target.checked; save(); sumReset = true; syncAll(); tick(false); if (S.summary.on) await askPermission(); };
    if (st) st.onchange = (e) => { const [h, m] = (e.target.value || '05:30').split(':').map(Number); S.summary.h = h; S.summary.m = m; save(); sumReset = true; syncAll(); toast(`Sabah özeti ${pad(h)}:${pad(m)}'da gelecek`); };
    const ha = sh.querySelector('#oHap');
    const ow = sh.querySelector('#oWeek'), ol = sh.querySelector('#oLock'), om = sh.querySelector('#oMini');
    if (ow) ow.onchange = async (e) => { S.weekly.on = e.target.checked; save(); syncAll(); tick(false); if (S.weekly.on) await askPermission(); };
    if (ol) ol.onchange = async (e) => {
      if (e.target.checked) {
        if (!(await bioAvailable())) { e.target.checked = false; toast('Telefonda parmak izi ya da ekran kilidi ayarlı değil'); return; }
        if (!(await bioAuth())) { e.target.checked = false; toast('Doğrulanamadı, kilit açılmadı'); return; }
        S.lock = true; save(); toast('Kilit açık. Uygulama her açılışta parmak izi soracak.');
      } else { S.lock = false; save(); }
      tick(false);
    };
    if (om) om.onclick = () => {
      tick(false);
      openSheet('Küçük widget', `<div class="clist">${S.pairs.map((p) => `<button class="selrow ${p.id === miniId() ? 'sel' : ''}" data-m="${esc(p.id)}"><span>${esc(pname(p))}</span><b>${Q[p.id] ? fmt(Q[p.id].v) : ''}</b></button>`).join('')}</div>`, (s2, close2) => {
        s2.querySelectorAll('[data-m]').forEach((x) => x.onclick = () => { S.mini = x.dataset.m; save(); pushWidget(); tick(true); close2(); om.querySelector('b').textContent = pname(S.pairs.find((p) => p.id === S.mini)); });
      });
    };
    const bs = sh.querySelector('#bkSave'), bl = sh.querySelector('#bkLoad'), bf = sh.querySelector('#bkFile');
    if (bs) bs.onclick = async () => {
      tick(true);
      const d = new Date(), name = `kur-yedek-${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}.json`;
      S.lastBackup = Date.now(); save();
      const r = await saveBackup(name, backupText());
      toast(r.saved ? 'Yedek Belgeler/Kur klasörüne kaydedildi' : r.shared ? 'Yedek gönderildi' : 'Yedek kaydedilemedi');
    };
    if (bl) bl.onclick = () => { tick(false); bf.value = ''; bf.click(); };
    if (bf) bf.onchange = async () => {
      const f = bf.files && bf.files[0]; if (!f) return;
      let data;
      try { data = JSON.parse(await f.text()); } catch { toast('Bu dosya okunamadı'); return; }
      if (!data || data.app !== 'kur' || !data.data || !data.data[KEY]) { toast('Bu bir Kur yedeği değil'); return; }
      let st; try { st = JSON.parse(data.data[KEY]); } catch { st = null; }
      const n = st ? `${(st.pairs || []).length} kur, ${(st.alarms || []).length} alarm, ${(st.debts || []).length} borç, ${((st.hold && st.hold.lots) || []).length} birikim kaydı` : '';
      const when = data.at ? new Date(data.at).toLocaleString('tr-TR', { day: 'numeric', month: 'long', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '';
      confirmRestore(`${when} tarihli yedek. İçinde ${n} var. Şu anki bilgilerin yerine bunlar gelecek.`, () => {
        for (const k of Object.keys(localStorage)) if (k.startsWith('kur.')) localStorage.removeItem(k);
        for (const [k, v] of Object.entries(data.data)) if (k.startsWith('kur.') && typeof v === 'string') localStorage.setItem(k, v);
        sessionStorage.setItem('kur.restored', '1');
        location.reload();
      });
    };
    if (ha) ha.onchange = (e) => { S.haptic = fx.haptic = e.target.checked; save(); };
  });
}

/* ---------- yedek ---------- */
function backupText() {
  const data = {};
  for (const k of Object.keys(localStorage)) if (k.startsWith('kur.')) data[k] = localStorage.getItem(k);
  return JSON.stringify({ app: 'kur', v: 1, at: new Date().toISOString(), data }, null, 1);
}
function confirmRestore(text, ok) {
  openSheet('Yedeği geri yükle', `<p class="lead">${esc(text)}</p><div class="krow"><button class="btn primary" id="rsOk">Geri yükle</button><button class="btn ghost" id="rsNo">Vazgeç</button></div>`, (sh, close) => {
    sh.querySelector('#rsOk').onclick = () => { tick(true); ok(); };
    sh.querySelector('#rsNo').onclick = () => { tick(false); close(); };
  });
}

/* ---------- kısa mesaj ---------- */
function toast(text) {
  const t = document.createElement('div');
  t.className = 'toast'; t.textContent = text;
  document.body.appendChild(t);
  if (reduced) { setTimeout(() => t.remove(), 2200); return; }
  animate(t, { opacity: [0, 1], transform: ['translate(-50%, 10px)', 'translate(-50%, 0)'] }, { duration: 0.25 });
  setTimeout(() => animate(t, { opacity: 0 }, { duration: 0.35 }).then(() => t.remove()), 2200);
}

/* ---------- tema ve tabela saati ---------- */
function applyTheme() {
  document.body.classList.toggle('th-airport', S.theme === 'airport');
  document.body.classList.toggle('th-pro', S.theme === 'pro' || S.theme === 'spot');
  document.body.classList.toggle('th-spot', S.theme === 'spot');
  const col = S.theme === 'airport' ? '#050505' : S.theme === 'spot' ? '#1F4D33' : S.theme === 'pro' ? '#0B1120' : '#0F1012';
  const m = document.querySelector('meta[name=theme-color]'); if (m) m.content = col;
  statusBarColor(col);
}
applyTheme();
const bclock = new Flap($('bclock'), 5);
function boardClock(instant) { bclock.set(hm(new Date()), { instant }); }
boardClock(true);
setInterval(() => { if (!document.hidden) boardClock(false); }, 15000);

/* ---------- altın borcu ---------- */
const debts = setupDebts({ S, save, Q, $, SV, I, openSheet, tick, toast, syncAll, alarmEditor, alarmsInto, target, checkAlarms, debtQuotes, askPermission });
$('bGold').onclick = () => { tick(false); debts.editor(); };
$('bAdd2').onclick = () => $('bAdd').click();

/* ---------- birikimler ---------- */
const hold = setupHold({ S, save, Q, $, SV, I, openSheet, tick, toast, pickCurrency });

/* ---------- kilit ---------- */
let lockFlap = null, authing = false, bgAt = 0;
async function unlock() {
  if (authing) return;
  authing = true;
  const ok = await bioAuth();
  authing = false; bgAt = 0;
  if (!ok) return;
  tick(true);
  const el = $('lock');
  if (reduced) { el.hidden = true; return; }
  animate(el, { opacity: [1, 0] }, { duration: 0.25 }).then(() => { el.hidden = true; el.style.opacity = ''; });
}
function lockNow() {
  const el = $('lock');
  if (!el.hidden) return;
  el.hidden = false;
  if (!lockFlap) lockFlap = new Flap($('lkLogo'), 3);
  lockFlap.reveal('KUR', 60);
  setTimeout(unlock, 350);
}
$('lkBtn').onclick = () => unlock();
onAppState((active) => {
  if (!active) { if (!authing) bgAt = Date.now(); return; }
  if (S.lock && bgAt && Date.now() - bgAt > 60000) lockNow();
  bgAt = 0;
});

/* ---------- geri tuşu ---------- */
// true dönerse bir şey kapatıldı demektir; false ise ana ekrandayız ve uygulama kapanır
function goBack() {
  if (!$('lock').hidden) return false;
  const sheets = document.querySelectorAll('.sheetwrap');
  if (sheets.length) { sheets[sheets.length - 1].querySelector('.x')?.click(); return true; }
  if (!$('banner').hidden) { $('banner').hidden = true; return true; }
  if (openPair) { closeDetail(true); return true; }
  if (debts.isOpen()) { debts.closeDebt(true); return true; }
  if (hold.isOpen()) { hold.close(true); return true; }
  return false;
}
onBackButton(goBack);

/* ---------- açılış ---------- */
if (S.lock) lockNow();
statusBar();
applyTheme();
debts.renderCards();
hold.renderCard();
renderBoard();
renderBell();
renderStatus();
logo.reveal('KUR', 150);
onNotificationTap((id) => { const t = target(id); if (t.debt) debts.open(t.debt); else if (S.pairs.some((x) => x.id === id)) openDetail(t.pair); });
(async () => {
  if (!reduced) animate('.row', { opacity: [0, 1], transform: ['translateY(10px)', 'translateY(0)'] }, { duration: 0.5, delay: stagger(0.06, { startDelay: 0.25 }) });
  await pullBack();
  syncAll();
  await refresh(true);
  if (sessionStorage.getItem('kur.restored')) { sessionStorage.removeItem('kur.restored'); toast('Yedek geri yüklendi'); }
  else if (!S.seen) setTimeout(() => openSettings(true), 900);
  setTimeout(() => autoBackup(backupText()), 4000);
})();
