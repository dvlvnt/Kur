// Döviz bürosu tabelası: her hane kendi kapağını çevirir

const DIGITS = ' 0123456789';
const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

/* ---------- tık sesi ---------- */
let actx = null, clickBuf = null, lastClick = 0;
export const fx = { sound: true, haptic: true, onTick: null };
function ensureAudio() {
  if (actx) return;
  try {
    actx = new (window.AudioContext || window.webkitAudioContext)();
    const n = Math.floor(actx.sampleRate * 0.012);
    clickBuf = actx.createBuffer(1, n, actx.sampleRate);
    const d = clickBuf.getChannelData(0);
    for (let i = 0; i < n; i++) { const e = Math.exp(-i / (n * 0.12)); d[i] = (Math.random() * 2 - 1) * e * 0.9 + Math.sin(i * 0.9) * e * 0.4; }
  } catch { actx = null; }
}
window.addEventListener('pointerdown', ensureAudio, { once: true, capture: true });
function click() {
  const now = performance.now();
  if (now - lastClick < 28) return;
  lastClick = now;
  if (fx.sound && actx && clickBuf) {
    if (actx.state !== 'running') actx.resume().catch(() => {});
    const s = actx.createBufferSource(), g = actx.createGain(), f = actx.createBiquadFilter();
    s.buffer = clickBuf; s.playbackRate.value = 0.8 + Math.random() * 0.5;
    f.type = 'bandpass'; f.frequency.value = 2200 + Math.random() * 1500; f.Q.value = 0.8;
    g.gain.value = 0.22;
    s.connect(f).connect(g).connect(actx.destination); s.start();
  }
  if (fx.haptic && fx.onTick) fx.onTick();
}

/* ---------- tek hane ---------- */
function cellHTML(ch) {
  const c = ch === ' ' ? '&nbsp;' : ch;
  return `<span class="hi"><b>${c}</b></span><span class="lo"><b>${c}</b></span><span class="lf ft"><b>${c}</b></span><span class="lf fb"><b>${c}</b></span>`;
}

class Cell {
  constructor(el, ch) {
    this.el = el; this.ch = ch; this.queue = []; this.busy = false;
    el.className = `fc${/[.,:]/.test(ch) ? ' narrow' : ''}${ch === ' ' ? ' blank' : ''}`;
    el.innerHTML = cellHTML(ch);
    [this.hi, this.lo, this.lt, this.lb] = el.children;
  }
  setNow(ch) {
    this.queue = []; this.ch = ch;
    const c = ch === ' ' ? ' ' : ch;
    for (const s of [this.hi, this.lo, this.lt, this.lb]) s.firstChild.textContent = c;
    this.lt.style.transform = ''; this.lb.style.transform = 'rotateX(90deg)';
    this.el.classList.toggle('narrow', /[.,:]/.test(ch));
    this.el.classList.toggle('blank', ch === ' ');
  }
  to(ch, delay = 0, speed = 1) {
    if (ch === this.ch && !this.busy && !this.queue.length) return;
    // rakamlarda aradaki değerlerden geçerek dön (en fazla 5 adım)
    const steps = [];
    const a = DIGITS.indexOf(this.queue.length ? this.queue[this.queue.length - 1] : this.ch), b = DIGITS.indexOf(ch);
    if (a > 0 && b > 0) {
      let i = a; let n = 0;
      while (i !== b && n < 5) { i = i % 10 + 1; if (i !== b) steps.push(DIGITS[i]); n++; }
    }
    steps.push(ch);
    this.queue.push(...steps);
    if (!this.busy) setTimeout(() => this.run(speed), delay);
  }
  run(speed) {
    if (!this.queue.length) { this.busy = false; return; }
    if (reduced) { this.setNow(this.queue.pop()); this.queue = []; this.busy = false; return; }
    this.busy = true;
    const next = this.queue.shift(), prev = this.ch;
    this.el.classList.remove('blank');
    const c = next === ' ' ? ' ' : next, p = prev === ' ' ? ' ' : prev;
    const dur = (this.queue.length ? 55 : 90) / speed;
    this.hi.firstChild.textContent = c;      // yeni değer üstte, kapak arkasında
    this.lt.firstChild.textContent = p;      // eski üst yarı düşüyor
    this.lb.firstChild.textContent = c;      // yeni alt yarı geliyor
    this.lo.firstChild.textContent = p;
    click();
    const a1 = this.lt.animate([{ transform: 'rotateX(0deg)' }, { transform: 'rotateX(-90deg)' }], { duration: dur, easing: 'ease-in', fill: 'forwards' });
    a1.onfinish = () => {
      const a2 = this.lb.animate([{ transform: 'rotateX(90deg)' }, { transform: 'rotateX(0deg)' }], { duration: dur * 0.9, easing: 'cubic-bezier(.3,1.5,.6,1)', fill: 'forwards' });
      a2.onfinish = () => {
        this.lo.firstChild.textContent = c;
        this.lt.firstChild.textContent = c;
        a1.cancel(); a2.cancel();
        this.lt.style.transform = ''; this.lb.style.transform = 'rotateX(90deg)';
        this.ch = next;
        this.el.classList.toggle('narrow', /[.,:]/.test(next));
        this.el.classList.toggle('blank', next === ' ');
        this.run(speed);
      };
    };
  }
}

/* ---------- haneler satırı ---------- */
export class Flap {
  constructor(el, width, opts = {}) {
    this.el = el; this.w = width; this.align = opts.align || 'right';
    el.classList.add('flap');
    el.innerHTML = '';
    this.cells = Array.from({ length: width }, () => { const s = document.createElement('span'); el.appendChild(s); return new Cell(s, ' '); });
    this.text = ' '.repeat(width);
  }
  fit(s) {
    s = String(s);
    if (s.length > this.w) s = s.slice(0, this.w);
    return this.align === 'right' ? s.padStart(this.w) : s.padEnd(this.w);
  }
  set(s, { instant = false, stagger = 22, speed = 1 } = {}) {
    s = this.fit(s);
    const changed = [];
    for (let i = 0; i < this.w; i++) if (s[i] !== this.text[i] || this.cells[i].busy) changed.push(i);
    this.text = s;
    if (instant) { for (let i = 0; i < this.w; i++) this.cells[i].setNow(s[i]); return; }
    // sağdan sola, sırayla
    changed.reverse().forEach((i, k) => this.cells[i].to(s[i], k * stagger, speed));
  }
  // ilk gösterim: tüm haneler karışık harflerden geçerek yerleşir
  reveal(s, delay = 0) {
    s = this.fit(s);
    this.text = s;
    this.cells.forEach((c, i) => {
      const ch = s[i];
      if (reduced) { c.setNow(ch); return; }
      if (ch === ' ') { c.setNow(' '); return; }
      const seq = [];
      for (let k = 0; k < 3 + (i % 3); k++) seq.push(DIGITS[1 + Math.floor(Math.random() * 10)]);
      c.queue.push(...seq, ch);
      setTimeout(() => c.run(1.3), delay + i * 35);
    });
  }
}

/* ---------- sayı biçimi ---------- */
export function dp(v) {
  const a = Math.abs(v);
  if (a === 0) return 2;
  return a < 0.01 ? 6 : a < 1 ? 5 : a < 100 ? 4 : a < 10000 ? 2 : 0;
}
export function fmt(v, d = dp(v)) {
  if (!isFinite(v)) return '-';
  return v.toLocaleString('tr-TR', { minimumFractionDigits: d, maximumFractionDigits: d });
}
export function pct(v) {
  if (!isFinite(v)) return '';
  const s = Math.abs(v).toLocaleString('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return `${v > 0 ? '+' : v < 0 ? '-' : ''}%${s}`;
}
