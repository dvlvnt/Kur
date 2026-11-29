// Kur verisi: Twelve Data (dakikalık, anahtarla), Frankfurter (resmi, anahtarsız), Binance (altın ve kripto)

export const OZ = 31.1034768; // 1 ons = gram

export const CURRENCIES = {
  EUR: 'Euro', USD: 'ABD doları', TRY: 'Türk lirası', PLN: 'Polonya zlotisi', GBP: 'İngiliz sterlini',
  CHF: 'İsviçre frangı', JPY: 'Japon yeni', CZK: 'Çek korunası', HUF: 'Macar forinti', RON: 'Rumen leyi',
  BGN: 'Bulgar levası', SEK: 'İsveç kronu', NOK: 'Norveç kronu', DKK: 'Danimarka kronu', UAH: 'Ukrayna grivnası',
  RUB: 'Rus rublesi', GEL: 'Gürcü larisi', AZN: 'Azerbaycan manatı', KZT: 'Kazak tengesi', AED: 'BAE dirhemi',
  SAR: 'Suudi riyali', QAR: 'Katar riyali', CAD: 'Kanada doları', AUD: 'Avustralya doları', CNY: 'Çin yuanı',
  INR: 'Hint rupisi', ILS: 'İsrail şekeli', EGP: 'Mısır lirası', RSD: 'Sırp dinarı', MKD: 'Makedon dinarı',
  XAUG: 'Gram altın', XAGG: 'Gram gümüş', BTC: 'Bitcoin', ETH: 'Ethereum',
};
// fiyatı Binance'ten (USDT karşılığı) alınan varlıklar
const BINANCE = { XAUG: { sym: 'PAXGUSDT', div: OZ }, BTC: { sym: 'BTCUSDT', div: 1 }, ETH: { sym: 'ETHUSDT', div: 1 } };
// Frankfurter'de ons fiyatıyla bulunan metaller (geçmiş için)
const METAL = { XAUG: 'XAU', XAGG: 'XAG' };
export const isAsset = (c) => c in BINANCE || c in METAL;

const MOCK = typeof location !== 'undefined' && /[?&]mock/.test(location.search);

/* ---------- bütçe (Twelve Data ücretsiz: dakikada 8, günde 800) ---------- */
const BKEY = 'kur.budget';
const utcDay = () => new Date().toISOString().slice(0, 10);
export function budget() {
  let b; try { b = JSON.parse(localStorage.getItem(BKEY) || 'null'); } catch { b = null; }
  if (!b || b.day !== utcDay()) b = { day: utcDay(), n: 0, min: 0, minAt: 0 };
  return b;
}
function spend(n) {
  const b = budget(), m = Math.floor(Date.now() / 60000);
  if (b.minAt !== m) { b.minAt = m; b.min = 0; }
  b.n += n; b.min += n;
  try { localStorage.setItem(BKEY, JSON.stringify(b)); } catch { /* yok */ }
}
export const DAILY = 790;
function canSpend(n) {
  const b = budget(), m = Math.floor(Date.now() / 60000);
  const min = b.minAt === m ? b.min : 0;
  return b.n + n <= DAILY && min + n <= 8;
}

/* ---------- yardımcılar ---------- */
let KEY = '';
export const setKey = (k) => { KEY = (k || '').trim(); };
export const hasKey = () => !!KEY;

async function getJSON(url, opt = {}) {
  const ctl = new AbortController();
  const t = setTimeout(() => ctl.abort(), 12000);
  try {
    const r = await fetch(url, { ...opt, signal: ctl.signal });
    const j = await r.json().catch(() => null);
    if (!r.ok && !(j && j.code)) throw new Error(`HTTP ${r.status}`);
    return j;
  } finally { clearTimeout(t); }
}
const ymd = (d) => d.toISOString().slice(0, 10);
const daysAgo = (n) => ymd(new Date(Date.now() - n * 864e5));

/* ---------- Twelve Data ---------- */
const TD = 'https://api.twelvedata.com';
const BAD = new Set(JSON.parse(localStorage.getItem('kur.bad') || '[]'));
export const isCross = (p) => !isAsset(p.b) && !isAsset(p.q) && BAD.has(`${p.b}/${p.q}`);
const markBad = (s) => { BAD.add(s); localStorage.setItem('kur.bad', JSON.stringify([...BAD])); };

async function tdQuote(symbols) {
  symbols = symbols.filter((s) => !BAD.has(s));
  if (!symbols.length || !KEY) return {};
  if (!canSpend(symbols.length)) throw Object.assign(new Error('limit'), { limit: true });
  spend(symbols.length);
  const j = await getJSON(`${TD}/quote?symbol=${encodeURIComponent(symbols.join(','))}&apikey=${encodeURIComponent(KEY)}`);
  if (j && j.status === 'error' && symbols.length > 1) throw new Error(j.message || 'Twelve Data hatası');
  if (j && j.status === 'error' && /api ?key/i.test(j.message || '')) throw Object.assign(new Error(j.message), { auth: true });
  const map = symbols.length === 1 ? { [symbols[0]]: j } : j;
  const out = {};
  for (const s of symbols) {
    const q = map && map[s];
    if (!q || q.status === 'error' || q.code) {
      if (q && (q.code === 400 || q.code === 404) && /symbol|not found|invalid/i.test(q.message || '')) markBad(s);
      continue;
    }
    const close = +q.close, prev = +q.previous_close;
    if (!isFinite(close)) continue;
    out[s] = { v: close, prev: isFinite(prev) && prev ? prev : null, t: (+q.timestamp || 0) * 1000 || Date.now(), open: q.is_market_open !== false, src: 'td' };
  }
  return out;
}

async function tdSeries(symbol, interval, size) {
  if (!KEY || BAD.has(symbol)) return null;
  if (!canSpend(1)) throw Object.assign(new Error('limit'), { limit: true });
  spend(1);
  const j = await getJSON(`${TD}/time_series?symbol=${encodeURIComponent(symbol)}&interval=${interval}&outputsize=${size}&timezone=Europe/Warsaw&apikey=${encodeURIComponent(KEY)}`);
  if (!j || j.status === 'error' || !Array.isArray(j.values)) return null;
  return j.values.map((r) => ({ t: Date.parse(r.datetime.replace(' ', 'T')), v: +r.close })).filter((p) => isFinite(p.v)).sort((a, b) => a.t - b.t);
}

export async function testKey(k) {
  const j = await getJSON(`${TD}/price?symbol=EUR/USD&apikey=${encodeURIComponent(k.trim())}`);
  spend(1);
  if (j && j.price) return true;
  throw new Error((j && j.message) || 'Anahtar doğrulanamadı');
}

/* ---------- Frankfurter ---------- */
const FF = 'https://api.frankfurter.dev/v2';
async function ffLatest(base, quotes) {
  const rows = await getJSON(`${FF}/rates?base=${base}&quotes=${quotes.join(',')}`);
  const out = {};
  if (Array.isArray(rows)) for (const r of rows) out[r.quote] = { v: +r.rate, t: Date.parse(r.date) };
  return out;
}
async function ffSeries(base, quote, from, group) {
  const rows = await getJSON(`${FF}/rates?base=${base}&quotes=${quote}&from=${from}${group ? `&group=${group}` : ''}`);
  if (!Array.isArray(rows)) return null;
  return rows.filter((r) => r.quote === quote).map((r) => ({ t: Date.parse(r.date), v: +r.rate })).sort((a, b) => a.t - b.t);
}

/* ---------- Binance ---------- */
const BN = 'https://data-api.binance.vision/api/v3';
async function bnTicker(sym) {
  const j = await getJSON(`${BN}/ticker/24hr?symbol=${sym}`);
  return { v: +j.lastPrice, prev: +j.openPrice, t: +j.closeTime };
}
async function bnKlines(sym, interval, limit) {
  const j = await getJSON(`${BN}/klines?symbol=${sym}&interval=${interval}&limit=${limit}`);
  return j.map((k) => ({ t: k[6], v: +k[4] }));
}

/* ---------- sahte veri (tarayıcıda deneme için) ---------- */
const MOCKV = { EUR: 1, USD: 1.08, TRY: 49.2, PLN: 4.24, GBP: 0.86, CHF: 0.94, XAUG: 1 / 88, BTC: 1 / 82000, ETH: 1 / 3100 };
function mockRate(b, q) { return (MOCKV[q] || 1) / (MOCKV[b] || 1); }
let mockT = 0;
function mockQuote(pairs) {
  mockT++;
  const out = {};
  for (const p of pairs) {
    const base = mockRate(p.b, p.q), w = Math.sin(mockT * 0.7 + p.b.length) * 0.002 + Math.sin(mockT * 0.13) * 0.004;
    out[p.id] = { v: base * (1 + w), prev: base * 0.996, t: Date.now(), open: true, src: 'td' };
  }
  return out;
}
function mockSeries(p, n, stepMs) {
  const base = mockRate(p.b, p.q), out = [];
  let v = base * 0.95;
  const now = Date.now();
  for (let i = 0; i < n; i++) {
    v *= 1 + (Math.sin(i * 0.21) * 0.0016 + Math.sin(i * 0.05) * 0.001 + (Math.random() - 0.48) * 0.003);
    out.push({ t: now - (n - i) * stepMs, v });
  }
  const k = base / v; return out.map((x) => ({ t: x.t, v: x.v * k }));
}

/* ---------- birleşik: anlık fiyatlar ---------- */
// p: {id, b, q}
const sym = (b, q) => `${b}/${q}`;

export async function quotes(pairs) {
  if (MOCK) return mockQuote(pairs);
  const out = {}, need = new Set();
  const plan = [];
  for (const p of pairs) {
    if (isAsset(p.b) || isAsset(p.q)) {
      // varlık: Binance USD fiyatı × USD/karşı para
      const a = isAsset(p.b) ? p.b : p.q, other = isAsset(p.b) ? p.q : p.b;
      plan.push({ p, kind: 'asset', a, other, inv: isAsset(p.q) });
      if (other !== 'USD') need.add(sym('USD', other));
    } else if (!BAD.has(sym(p.b, p.q))) {
      plan.push({ p, kind: 'td', s: sym(p.b, p.q) }); need.add(sym(p.b, p.q));
    } else {
      // çapraz: B/USD × USD/Q
      plan.push({ p, kind: 'cross' });
      if (p.b !== 'USD') need.add(sym(p.b, 'USD'));
      if (p.q !== 'USD') need.add(sym('USD', p.q));
    }
  }
  let td = {}, tdErr = null;
  if (KEY && need.size) {
    try { td = await tdQuote([...need]); } catch (e) { tdErr = e; }
    // ilk kez desteklenmeyen çıktıysa çapraz hesapla
    const retry = plan.filter((x) => x.kind === 'td' && !td[x.s] && BAD.has(x.s));
    if (retry.length && !tdErr) {
      const extra = new Set();
      for (const x of retry) { x.kind = 'cross'; if (x.p.b !== 'USD') extra.add(sym(x.p.b, 'USD')); if (x.p.q !== 'USD') extra.add(sym('USD', x.p.q)); }
      try { Object.assign(td, await tdQuote([...extra].filter((s) => !td[s]))); } catch { /* sonra */ }
    }
  }
  // Frankfurter yedeği: anahtar yoksa ya da eksik kalanlar
  const ffNeed = new Map();
  const usdTo = (c) => (c === 'USD' ? { v: 1, prev: 1, src: 'td' } : td[sym('USD', c)]);
  const toUSD = (c) => (c === 'USD' ? { v: 1, prev: 1, src: 'td' } : td[sym(c, 'USD')]);
  for (const x of plan) {
    if (x.kind === 'td' && !td[x.s]) ffNeed.set(x.p.b, [...(ffNeed.get(x.p.b) || []), x.p.q]);
    if (x.kind === 'cross' && !(toUSD(x.p.b) && usdTo(x.p.q))) ffNeed.set(x.p.b, [...(ffNeed.get(x.p.b) || []), x.p.q]);
    if (x.kind === 'asset' && !usdTo(x.other)) ffNeed.set('USD', [...(ffNeed.get('USD') || []), x.other]);
  }
  const ff = {};
  await Promise.all([...ffNeed].map(async ([b, qs]) => {
    try { const r = await ffLatest(b, [...new Set(qs)]); for (const q in r) ff[sym(b, q)] = { ...r[q], prev: null, open: true, src: 'ff' }; } catch { /* yok */ }
  }));
  const assets = {};
  await Promise.all([...new Set(plan.filter((x) => x.kind === 'asset').map((x) => x.a))].map(async (a) => {
    try { assets[a] = await bnTicker(BINANCE[a].sym); } catch { /* yok */ }
  }));
  for (const x of plan) {
    const p = x.p;
    if (x.kind === 'td') out[p.id] = td[x.s] || ff[x.s] || null;
    else if (x.kind === 'cross') {
      const a = toUSD(p.b), c = usdTo(p.q);
      if (a && c) out[p.id] = { v: a.v * c.v, prev: a.prev && c.prev ? a.prev * c.prev : null, t: Date.now(), open: a.open !== false, src: 'td' };
      else out[p.id] = ff[sym(p.b, p.q)] || null;
    } else {
      const as = assets[x.a];
      const fx = usdTo(x.other) || ff[sym('USD', x.other)];
      if (as && fx) {
        const unit = as.v / BINANCE[x.a].div, unitPrev = as.prev / BINANCE[x.a].div;
        let v = unit * fx.v, prev = unitPrev * (fx.prev || fx.v);
        if (x.inv) { v = 1 / v; prev = 1 / prev; }
        out[p.id] = { v, prev, t: as.t, open: true, src: 'bn' };
      } else out[p.id] = null;
    }
  }
  if (tdErr && tdErr.auth) out.__auth = true;
  if (tdErr && tdErr.limit) out.__limit = true;
  return out;
}

/* ---------- birleşik: grafik ---------- */
export const RANGES = [
  { id: '1G', label: '1 gün', days: 1 },
  { id: '1H', label: '1 hafta', days: 7 },
  { id: '1A', label: '1 ay', days: 31 },
  { id: '3A', label: '3 ay', days: 92 },
  { id: '1Y', label: '1 yıl', days: 366 },
  { id: '5Y', label: '5 yıl', days: 1830 },
];
const cache = new Map();

export async function series(p, rangeId) {
  const r = RANGES.find((x) => x.id === rangeId);
  const ck = `${p.id}|${rangeId}`, hit = cache.get(ck);
  const ttl = rangeId === '1G' ? 5 * 60e3 : rangeId === '1H' ? 30 * 60e3 : 6 * 3600e3;
  if (hit && Date.now() - hit.at < ttl) return hit.data;
  let data = null, note = '';
  if (MOCK) {
    data = rangeId === '1G' ? mockSeries(p, 288, 300e3) : rangeId === '1H' ? mockSeries(p, 168, 3600e3) : mockSeries(p, Math.min(r.days, 400), r.days * 864e5 / Math.min(r.days, 400));
  } else if (isAsset(p.b) || isAsset(p.q)) {
    const a = isAsset(p.b) ? p.b : p.q, other = isAsset(p.b) ? p.q : p.b, inv = isAsset(p.q);
    if (rangeId === '1G' || rangeId === '1H' || !(a in METAL)) {
      const [iv, lim] = rangeId === '1G' ? ['5m', 288] : rangeId === '1H' ? ['1h', 168] : ['1d', Math.min(1000, r.days)];
      const k = await bnKlines(BINANCE[a].sym, iv, lim);
      let fx = 1;
      if (other !== 'USD') { const q = await quotes([{ id: 'x', b: 'USD', q: other }]); fx = q.x ? q.x.v : NaN; }
      data = k.map((x) => ({ t: x.t, v: x.v / BINANCE[a].div * fx }));
      if (rangeId !== '1G' && rangeId !== '1H') note = 'Geçmiş, bugünkü kurla çevrildi';
    } else {
      const s = await ffSeries(METAL[a], other, daysAgo(r.days), r.days > 400 ? 'week' : '');
      data = s && s.map((x) => ({ t: x.t, v: x.v / OZ }));
    }
    if (data && inv) data = data.map((x) => ({ t: x.t, v: 1 / x.v }));
  } else if (rangeId === '1G' || rangeId === '1H') {
    const [iv, size] = rangeId === '1G' ? ['5min', 288] : ['1h', 168];
    if (!KEY) note = 'Gün içi grafik için Twelve Data anahtarı gerekir';
    else {
      const s = sym(p.b, p.q);
      if (!BAD.has(s)) data = await tdSeries(s, iv, size);
      if (!data) {
        const [a, c] = await Promise.all([p.b === 'USD' ? null : tdSeries(sym(p.b, 'USD'), iv, size), p.q === 'USD' ? null : tdSeries(sym('USD', p.q), iv, size)]);
        if ((a || p.b === 'USD') && (c || p.q === 'USD')) {
          const cm = c && new Map(c.map((x) => [x.t, x.v]));
          data = (a || c).map((x) => {
            const av = a ? x.v : 1, cv = c ? (a ? cm.get(x.t) : x.v) : 1;
            return cv ? { t: x.t, v: av * cv } : null;
          }).filter(Boolean);
        }
      }
    }
  } else {
    data = await ffSeries(p.b, p.q, daysAgo(r.days), r.days > 400 ? 'week' : '');
  }
  if (data && data.length) {
    data = data.filter((x) => isFinite(x.v) && x.v > 0);
    cache.set(ck, { at: Date.now(), data: { pts: data, note } });
  }
  return { pts: data || [], note };
}

// satırlardaki küçük 30 günlük çizgi (ücretsiz kaynaklardan)
export async function spark(p) {
  try { return (await series(p, '1A')).pts; } catch { return []; }
}
