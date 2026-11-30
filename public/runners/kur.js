// Kur arka plan işleri (~15 dakikada bir): alarm kontrolü, sabah özeti, ana ekran widget'ı.
// Bu dosya web görünümünde değil, ayrı bir JavaScript ortamında çalışır.

var OZ = 31.1034768;
var BIN = { XAUG: ['PAXGUSDT', OZ], BTC: ['BTCUSDT', 1], ETH: ['ETHUSDT', 1] };
var METAL = { XAGG: 'XAG' };
var DAILY = 790, RUNNER_CAP = 300;

function kvGet(k, d) {
  try {
    var r = CapacitorKV.get(k);
    var v = typeof r === 'string' ? r : (r && r.value);
    return v ? JSON.parse(v) : d;
  } catch (e) { return d; }
}
function kvSet(k, v) { CapacitorKV.set(k, JSON.stringify(v)); }
function pad(n) { return (n < 10 ? '0' : '') + n; }
// telefonun yerel saati (uygulamadan gelen saat dilimi farkıyla)
function localNow(cfg) { return new Date(Date.now() - (cfg.tzOff || 0) * 60000); }
function dayKey(cfg) { return localNow(cfg).toISOString().slice(0, 10); }
function utcDay() { return new Date().toISOString().slice(0, 10); }

function dpOf(v) { var a = Math.abs(v); return a === 0 ? 2 : a < 1 ? 5 : a < 100 ? 4 : a < 10000 ? 2 : 0; }
function fmt(v, d) {
  if (d === undefined) d = dpOf(v);
  var s = Math.abs(v).toFixed(d).split('.');
  var i = s[0].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return (v < 0 ? '-' : '') + (s[1] ? i + ',' + s[1] : i);
}
function pct(c) { return (c > 0 ? '+' : c < 0 ? '-' : '') + '%' + Math.abs(c).toFixed(2).replace('.', ','); }
function label(id) { return id.replace('XAUG', 'ALTIN').replace('XAGG', 'GÜMÜŞ'); }

async function getJSON(url) { var r = await fetch(url); return await r.json(); }

async function tdQuote(key, syms, budget, cfg) {
  if (!key || !syms.length) return {};
  var h = localNow(cfg).getUTCHours();
  if (h < 6) return {}; // gece: ücretsiz kaynaklar yeter
  if (budget.n + syms.length > DAILY || budget.r + syms.length > RUNNER_CAP) return {};
  budget.n += syms.length; budget.r += syms.length;
  var j = await getJSON('https://api.twelvedata.com/quote?symbol=' + encodeURIComponent(syms.join(',')) + '&apikey=' + encodeURIComponent(key));
  var map = {};
  if (syms.length === 1) map[syms[0]] = j; else map = j || {};
  var out = {};
  for (var i = 0; i < syms.length; i++) {
    var q = map[syms[i]];
    if (q && !q.code && isFinite(+q.close)) out[syms[i]] = { v: +q.close, prev: +q.previous_close || null };
  }
  return out;
}
async function ffRate(b, q) {
  try { var j = await getJSON('https://api.frankfurter.dev/v2/rate/' + b + '/' + q); return j && j.rate ? { v: +j.rate, prev: null } : null; } catch (e) { return null; }
}
async function binance(sym) {
  var j = await getJSON('https://data-api.binance.vision/api/v3/ticker/24hr?symbol=' + sym);
  return { v: +j.lastPrice, prev: +j.openPrice };
}

function symsFor(p) {
  var out = [];
  if (p.debt) return ['USD/TRY'];
  if (BIN[p.b] || BIN[p.q]) { var o = BIN[p.b] ? p.q : p.b; if (o !== 'USD') out.push('USD/' + o); }
  else if (METAL[p.b] || METAL[p.q]) { /* yalnızca resmi kaynak */ }
  else if (p.cross) { if (p.b !== 'USD') out.push(p.b + '/USD'); if (p.q !== 'USD') out.push('USD/' + p.q); }
  else out.push(p.b + '/' + p.q);
  return out;
}

async function priceOf(p, td) {
  if (p.debt) {
    var gp = await priceOf({ b: 'XAUG', q: 'TRY' }, td);
    return gp ? { v: gp.v * p.has, prev: gp.prev ? gp.prev * p.has : null } : null;
  }
  var b = p.b, q = p.q;
  if (BIN[b] || BIN[q]) {
    var a = BIN[b] ? b : q, other = BIN[b] ? q : b;
    var t = await binance(BIN[a][0]);
    var fx = other === 'USD' ? { v: 1, prev: 1 } : (td['USD/' + other] || await ffRate('USD', other));
    if (!fx) return null;
    var v = t.v / BIN[a][1] * fx.v, prev = t.prev / BIN[a][1] * (fx.prev || fx.v);
    return BIN[q] ? { v: 1 / v, prev: 1 / prev } : { v: v, prev: prev };
  }
  if (METAL[b]) { var m = await ffRate(METAL[b], q); return m ? { v: m.v / OZ, prev: null } : null; }
  var s = b + '/' + q;
  if (td[s]) return td[s];
  if (td[b + '/USD'] && td['USD/' + q]) {
    var x = td[b + '/USD'], y = td['USD/' + q];
    return { v: x.v * y.v, prev: x.prev && y.prev ? x.prev * y.prev : null };
  }
  return await ffRate(b, q);
}

function checkAlarms(cfg, prices, state) {
  var nid = 3000 + (Date.now() % 1000);
  (cfg.alarms || []).forEach(function (a) {
    if (!a.active) return;
    var pr = prices[a.pair]; if (!pr) return;
    var st = state[a.id] || { armed: true };
    if (st.done) return;
    var pd = cfg.pairs[a.pair] || {};
    var isDebt = !!pd.debt, name = isDebt ? (pd.name || 'Altın borcu') : label(a.pair);
    var V = isDebt ? fmt(a.value, 0) : fmt(a.value), C = isDebt ? fmt(pr.v, 0) : fmt(pr.v);
    var hit = false, txt = '', away = true;
    if (a.type === 'up' && pr.v >= a.value) { hit = true; txt = isDebt ? name + ': altın borcun ' + V + " TL'yi geçti, şimdi " + C + ' TL' : name + ' ' + V + ' üstüne çıktı: ' + C; }
    if (a.type === 'down' && pr.v <= a.value) { hit = true; txt = isDebt ? name + ': altın borcun ' + V + " TL'nin altına indi, şimdi " + C + ' TL' : name + ' ' + V + ' altına indi: ' + C; }
    if (a.type === 'near') {
      var side = pr.v > a.value ? 1 : pr.v < a.value ? -1 : 0, dist = Math.abs(pr.v - a.value) / a.value;
      var crossed = st.side != null && side !== 0 && side !== st.side;
      if (dist <= 0.005 || crossed) { hit = true; txt = isDebt ? name + ': altın borcun ' + V + ' TL seviyesine geldi, şimdi ' + C + ' TL' : name + ' ' + V + ' seviyesine geldi: ' + C; }
      away = dist > 0.01;
      if (side !== 0) st.side = side;
    }
    if (a.type === 'chg' && pr.prev) {
      var c = (pr.v - pr.prev) / pr.prev * 100;
      if (Math.abs(c) >= a.value) { hit = true; txt = name + ' bugün ' + pct(c) + ': ' + C; }
    }
    if (hit && st.armed) {
      CapacitorNotifications.schedule([{ id: nid++, title: isDebt ? 'Altın borcu alarmı' : 'Kur alarmı', body: txt, channelId: 'kur-alarm', smallIcon: 'ic_stat_kur', autoCancel: true }]);
      st.armed = false; st.firedAt = Date.now();
      if (!a.repeat) st.done = true;
    } else if (!hit && a.repeat && (a.type !== 'near' || away)) st.armed = true;
    state[a.id] = st;
  });
}

function summaryText(cfg, prices) {
  var lines = [];
  (cfg.summary.pairs || []).forEach(function (id) {
    var p = prices[id]; if (!p) return;
    var c = p.prev ? ' (' + pct((p.v - p.prev) / p.prev * 100) + ')' : '';
    lines.push(label(id) + ' ' + fmt(p.v) + c);
  });
  var g = prices['XAUG/TRY'];
  if (g && cfg.debts && cfg.debts.length) {
    var has = 0; cfg.debts.forEach(function (d) { has += d.has; });
    if (has > 0.005) lines.push('Altın borcun ≈ ' + fmt(has * g.v, 0) + ' TL');
  }
  return lines;
}

// zirve uyarısı: kur son 30 günün en yükseğini geçince, günde en fazla bir kez
function checkPeaks(cfg, prices) {
  var peaks = cfg.peaks || {}, st = kvGet('kur.peak', {}), nid = 4300;
  for (var id in peaks) {
    var p = prices[id]; if (!p) continue;
    var s = st[id] || {};
    var hi = peaks[id].hi;
    // uygulamanın verdiği zirve 30 günden eskiyse arka planda gördüğümüz en yüksek kullanılır
    if (s.hi && s.at && s.at > (peaks[id].at || 0) && Date.now() - s.at < 30 * 864e5) hi = Math.max(hi, s.hi);
    if (p.v > hi * 1.0005 && Date.now() - (s.last || 0) > 20 * 3600e3) {
      CapacitorNotifications.schedule([{ id: nid++, title: label(id) + ' 30 günün zirvesinde', body: 'Şimdi ' + fmt(p.v) + '. Önceki en yüksek ' + fmt(hi) + '. Para göndermek için iyi bir an.', channelId: 'kur-alarm', smallIcon: 'ic_stat_kur', autoCancel: true }]);
      s.last = Date.now();
    }
    if (p.v > (s.hi || 0) || !s.at || Date.now() - s.at > 30 * 864e5) { s.hi = Math.max(p.v, hi); s.at = Date.now(); }
    st[id] = s;
  }
  kvSet('kur.peak', st);
}

// haftalık rapor
function weekly(cfg, prices, hasDebt) {
  var wk = cfg.weekly || {}, prev = kvGet('kur.wsnap', null), snap = { pairs: {} }, lines = [];
  var gp = prices['XAUG/TRY'];
  if (hasDebt > 0.005 && gp) {
    snap.debt = hasDebt * gp.v; snap.pm = 1;
    var t = 'Altın borcun ' + fmt(snap.debt, 0) + ' TL';
    if (prev && prev.debt && prev.pm) { var dd = snap.debt - prev.debt; t += ', geçen haftaya göre ' + (dd >= 0 ? '+' : '-') + fmt(Math.abs(dd), 0) + ' TL'; }
    lines.push(t);
  }
  var h = wk.hold || {}, base = h.base || 'TRY', val = 0, ok = false;
  for (var c in (h.amts || {})) {
    var r = c === base ? 1 : (prices[c + '/' + base] && prices[c + '/' + base].v);
    if (r) { val += h.amts[c] * r; ok = true; }
  }
  if (ok && val > 0) {
    snap.hold = val;
    var u = base === 'TRY' ? 'TL' : base;
    var t2 = 'Birikimin ' + fmt(val, 0) + ' ' + u;
    if (prev && prev.hold && prev.base === base) { var hd = (val - prev.hold) / prev.hold * 100; t2 += ' (' + pct(hd) + ')'; }
    lines.push(t2);
    snap.base = base;
  }
  (wk.pairs || []).forEach(function (id) {
    var p = prices[id]; if (!p) return;
    snap.pairs[id] = p.v;
    var x = label(id) + ' ' + fmt(p.v);
    if (prev && prev.pairs && prev.pairs[id]) x += ' (' + pct((p.v - prev.pairs[id]) / prev.pairs[id] * 100) + ')';
    lines.push(x);
  });
  if (!lines.length) return;
  CapacitorNotifications.schedule([{ id: 4200, title: prev ? 'Haftalık rapor' : 'Haftalık rapor (ilk hafta)', body: lines.slice(0, 2).join(' · '), largeBody: lines.join('\n'), channelId: 'kur-ozet', smallIcon: 'ic_stat_kur', autoCancel: true }]);
  kvSet('kur.wsnap', snap);
  kvSet('kur.wkday', dayKey(cfg));
}

// yerel saati SimpleDateFormat'ın beklediği biçimde yaz (sonundaki Z harf olarak okunur)
function localStamp(cfg, h, m) {
  var d = localNow(cfg);
  return d.getUTCFullYear() + '-' + pad(d.getUTCMonth() + 1) + '-' + pad(d.getUTCDate()) + 'T' + pad(h) + ':' + pad(m) + ':00.000Z';
}

async function work(cfg) {
  var state = kvGet('kur.state', {});
  var budget = kvGet('kur.rb', { day: utcDay(), n: 0, r: 0 });
  if (budget.day !== utcDay()) budget = { day: utcDay(), n: 0, r: 0 };
  if (cfg.usedDay === utcDay()) budget.n = Math.max(budget.n, cfg.used || 0);

  // hangi kurlar lazım
  var need = {};
  (cfg.alarms || []).forEach(function (a) { if (a.active && cfg.pairs[a.pair]) need[a.pair] = cfg.pairs[a.pair]; });
  (cfg.widget || []).forEach(function (id) { if (cfg.pairs[id]) need[id] = cfg.pairs[id]; });
  var sum = cfg.summary || {};
  var now = localNow(cfg), mins = now.getUTCHours() * 60 + now.getUTCMinutes(), T = (sum.h || 0) * 60 + (sum.m || 0);
  var sumDay = kvGet('kur.sumday', '');
  var sumDue = sum.on && sumDay !== dayKey(cfg) && mins >= T - 120 && mins <= T + 120;
  if (sumDue) (sum.pairs || []).forEach(function (id) { if (cfg.pairs[id]) need[id] = cfg.pairs[id]; });
  if (sumDue && cfg.debts && cfg.debts.length) need['XAUG/TRY'] = { b: 'XAUG', q: 'TRY' };

  if (cfg.mini && cfg.pairs[cfg.mini]) need[cfg.mini] = cfg.pairs[cfg.mini];
  var peaks = cfg.peaks || {};
  for (var pk in peaks) if (cfg.pairs[pk]) need[pk] = cfg.pairs[pk];
  var hasDebt = 0, rawDebt = 0; (cfg.debts || []).forEach(function (d) { hasDebt += d.has; rawDebt += (d.raw != null ? d.raw : d.has); });
  if (hasDebt > 0.005) need['XAUG/TRY'] = { b: 'XAUG', q: 'TRY' };

  // haftalık rapor: pazar 18:00'den sonra, haftada bir
  var wk = cfg.weekly || {};
  var wkDue = wk.on && now.getUTCDay() === 0 && mins >= 18 * 60 && kvGet('kur.wkday', '') !== dayKey(cfg);
  var wkNeed = {};
  if (wkDue) {
    (wk.pairs || []).forEach(function (id) { if (cfg.pairs[id]) need[id] = cfg.pairs[id]; });
    var hb = (wk.hold && wk.hold.base) || 'TRY';
    for (var c in ((wk.hold && wk.hold.amts) || {})) if (c !== hb) wkNeed[c + '/' + hb] = { b: c, q: hb };
  }

  var syms = {}, wfree = {};
  (cfg.widget || []).slice(3).forEach(function (id) { wfree[id] = 1; });
  if ((cfg.widget || []).slice(0, 3).indexOf('XAUG/TRY') < 0) wfree['XAUG/TRY'] = 1;
  (cfg.alarms || []).forEach(function (a) { if (a.active) delete wfree[a.pair]; });
  for (var id in need) if (!wfree[id]) symsFor(need[id]).forEach(function (s) { syms[s] = 1; });
  var td = {};
  try { td = await tdQuote(cfg.key, Object.keys(syms), budget, cfg); } catch (e) { td = {}; }
  kvSet('kur.rb', budget);

  var prices = {};
  for (var k in need) { try { prices[k] = await priceOf(need[k], td); } catch (e) { prices[k] = null; } }

  for (var wn in wkNeed) { try { prices[wn] = await priceOf(wkNeed[wn], {}); } catch (e) { prices[wn] = null; } }

  checkAlarms(cfg, prices, state);
  kvSet('kur.state', state);
  checkPeaks(cfg, prices);

  // ana ekran widget'ı
  if (cfg.widget && cfg.widget.length) {
    var rows = [];
    cfg.widget.forEach(function (id) {
      var p = prices[id]; if (!p) return;
      var c = p.prev ? (p.v - p.prev) / p.prev * 100 : null;
      rows.push({ n: label(id), v: fmt(p.v), c: c == null ? '' : pct(c), d: c == null ? 0 : c > 0.05 ? 1 : c < -0.05 ? -1 : 0 });
    });
    if (rows.length) {
      var wd = { at: pad(now.getUTCHours()) + ':' + pad(now.getUTCMinutes()), rows: rows };
      var mp = cfg.mini && prices[cfg.mini];
      if (mp) { var mc = mp.prev ? (mp.v - mp.prev) / mp.prev * 100 : null; wd.mini = { n: label(cfg.mini), v: fmt(mp.v), c: mc == null ? '' : pct(mc), d: mc == null ? 0 : mc > 0.05 ? 1 : mc < -0.05 ? -1 : 0 }; }
      var gp = prices['XAUG/TRY'];
      if (gp && hasDebt > 0.005) {
        var gc = gp.prev ? (gp.v - gp.prev) / gp.prev * 100 : null;
        wd.debt = { v: fmt(hasDebt * gp.v, 0) + ' TL', s: rawDebt.toFixed(2).replace('.', ',') + ' gr has altın · kuyumcu fiyatı', c: gc == null ? '' : pct(gc), d: gc == null ? 0 : gc > 0.05 ? -1 : gc < -0.05 ? 1 : 0 };
      }
      kvSet('kur.widget', wd);
    }
  }

  if (wkDue) weekly(cfg, prices, hasDebt);

  // sabah özeti: saatinden önce hazırlanıp tam saatinde gösterilir
  if (sumDue) {
    var lines = summaryText(cfg, prices);
    if (lines.length) {
      var n = { id: 4100, title: 'Günaydın, bugünün kurları', body: lines.slice(0, 2).join(' · '), largeBody: lines.join('\n'), channelId: 'kur-ozet', smallIcon: 'ic_stat_kur', autoCancel: true };
      if (mins < T) n.scheduleAt = localStamp(cfg, sum.h, sum.m);
      CapacitorNotifications.schedule([n]);
      kvSet('kur.sumday', dayKey(cfg));
    }
  }
}

addEventListener('check', function (resolve, reject) {
  var cfg = kvGet('kur.cfg', null);
  if (!cfg) { resolve(); return; }
  work(cfg).then(function () { resolve(); }, function (e) { reject(e); });
});

// uygulama ayarları gönderir
addEventListener('sync', function (resolve, reject, args) {
  try {
    kvSet('kur.cfg', args.cfg);
    if (args.state) kvSet('kur.state', args.state);
    if (args.widget) kvSet('kur.widget', args.widget);
    if (args.resetSummary) kvSet('kur.sumday', '');
    resolve();
  } catch (e) { reject(e); }
});

// uygulama açıldığında arka planda olanları sorar
addEventListener('pull', function (resolve) {
  resolve({ state: kvGet('kur.state', {}), rb: kvGet('kur.rb', null) });
});
