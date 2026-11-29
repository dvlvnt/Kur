// Kur arka plan kontrolü: uygulama kapalıyken ~15 dakikada bir alarmlara bakar.
// Bu dosya web görünümünde değil, ayrı bir JavaScript ortamında çalışır.

var OZ = 31.1034768;
var BIN = { XAUG: ['PAXGUSDT', OZ], BTC: ['BTCUSDT', 1], ETH: ['ETHUSDT', 1] };
var DAILY = 790, RUNNER_CAP = 320;

function kvGet(k, d) {
  try { var r = CapacitorKV.get(k); var v = r && r.value; return v ? JSON.parse(v) : d; } catch (e) { return d; }
}
function kvSet(k, v) { CapacitorKV.set(k, JSON.stringify(v)); }
function today() { return new Date().toISOString().slice(0, 10); }

function fmt(v) {
  var a = Math.abs(v), d = a < 1 ? 5 : a < 100 ? 4 : a < 10000 ? 2 : 0;
  var s = v.toFixed(d).split('.');
  var i = s[0].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return s[1] ? i + ',' + s[1] : i;
}

async function getJSON(url) {
  var r = await fetch(url);
  return await r.json();
}

async function tdQuote(key, syms, budget) {
  if (!key || !syms.length) return {};
  if (budget.n + syms.length > DAILY || budget.r + syms.length > RUNNER_CAP) return {};
  budget.n += syms.length; budget.r += syms.length;
  var j = await getJSON('https://api.twelvedata.com/quote?symbol=' + encodeURIComponent(syms.join(',')) + '&apikey=' + encodeURIComponent(key));
  var map = syms.length === 1 ? {} : j;
  if (syms.length === 1) map[syms[0]] = j;
  var out = {};
  for (var i = 0; i < syms.length; i++) {
    var q = map[syms[i]];
    if (q && !q.code && isFinite(+q.close)) out[syms[i]] = { v: +q.close, prev: +q.previous_close || null };
  }
  return out;
}

async function ffRate(b, q) {
  var j = await getJSON('https://api.frankfurter.dev/v2/rate/' + b + '/' + q);
  return j && j.rate ? { v: +j.rate, prev: null } : null;
}

async function binance(sym) {
  var j = await getJSON('https://data-api.binance.vision/api/v3/ticker/24hr?symbol=' + sym);
  return { v: +j.lastPrice, prev: +j.openPrice };
}

async function priceOf(p, td, key) {
  var b = p.b, q = p.q;
  if (BIN[b] || BIN[q]) {
    var a = BIN[b] ? b : q, other = BIN[b] ? q : b;
    var t = await binance(BIN[a][0]);
    var fx = other === 'USD' ? { v: 1, prev: 1 } : (td['USD/' + other] || await ffRate('USD', other));
    if (!fx) return null;
    var v = t.v / BIN[a][1] * fx.v, prev = t.prev / BIN[a][1] * (fx.prev || fx.v);
    return BIN[q] ? { v: 1 / v, prev: 1 / prev } : { v: v, prev: prev };
  }
  var s = b + '/' + q;
  if (td[s]) return td[s];
  if (td[b + '/USD'] && td['USD/' + q]) return { v: td[b + '/USD'].v * td['USD/' + q].v, prev: null };
  return await ffRate(b, q);
}

async function check(resolve, reject) {
  try {
    var cfg = kvGet('kur.cfg', null);
    if (!cfg || !cfg.alarms || !cfg.alarms.length) { resolve(); return; }
    var state = kvGet('kur.state', {});
    var budget = kvGet('kur.rb', { day: today(), n: 0, r: 0 });
    if (budget.day !== today()) budget = { day: today(), n: 0, r: 0 };
    if (typeof cfg.used === 'number' && cfg.usedDay === today()) budget.n = Math.max(budget.n, cfg.used);

    var active = cfg.alarms.filter(function (a) { return a.active; });
    var pairs = {}, syms = {};
    active.forEach(function (a) {
      var p = cfg.pairs[a.pair]; if (!p) return;
      pairs[a.pair] = p;
      if (BIN[p.b] || BIN[p.q]) { var o = BIN[p.b] ? p.q : p.b; if (o !== 'USD') syms['USD/' + o] = 1; }
      else if (p.cross) { if (p.b !== 'USD') syms[p.b + '/USD'] = 1; if (p.q !== 'USD') syms['USD/' + p.q] = 1; }
      else syms[p.b + '/' + p.q] = 1;
    });
    var td = {};
    try { td = await tdQuote(cfg.key, Object.keys(syms), budget); } catch (e) { td = {}; }
    kvSet('kur.rb', budget);

    var prices = {};
    for (var id in pairs) { try { prices[id] = await priceOf(pairs[id], td, cfg.key); } catch (e) { prices[id] = null; } }

    var nid = 3000;
    active.forEach(function (a) {
      var pr = prices[a.pair]; if (!pr) return;
      var st = state[a.id] || { armed: true };
      var hit = false, txt = '';
      var name = a.pair.replace('XAUG', 'Gram altın');
      if (a.type === 'up' && pr.v >= a.value) { hit = true; txt = name + ' ' + fmt(a.value) + ' üstüne çıktı: ' + fmt(pr.v); }
      if (a.type === 'down' && pr.v <= a.value) { hit = true; txt = name + ' ' + fmt(a.value) + ' altına indi: ' + fmt(pr.v); }
      if (a.type === 'chg' && pr.prev) {
        var c = (pr.v - pr.prev) / pr.prev * 100;
        if (Math.abs(c) >= a.value) { hit = true; txt = name + ' bugün %' + Math.abs(c).toFixed(2).replace('.', ',') + (c > 0 ? ' yükseldi' : ' düştü') + ': ' + fmt(pr.v); }
      }
      if (hit && st.armed) {
        CapacitorNotifications.schedule([{ id: nid++, title: 'Kur alarmı', body: txt, channelId: 'kur-alarm', smallIcon: 'ic_stat_kur', autoCancel: true, extra: { pair: a.pair } }]);
        st.armed = false; st.firedAt = Date.now(); st.fired = true;
        if (!a.repeat) st.done = true;
      } else if (!hit && a.repeat) {
        // koşul ortadan kalkınca tekrar kur
        st.armed = true;
      }
      state[a.id] = st;
    });
    kvSet('kur.state', state);
    resolve();
  } catch (err) {
    reject(err);
  }
}

addEventListener('check', function (resolve, reject) { check(resolve, reject); });

// uygulama ayarları gönderir
addEventListener('sync', function (resolve, reject, args) {
  try {
    kvSet('kur.cfg', args.cfg);
    if (args.state) kvSet('kur.state', args.state);
    resolve();
  } catch (e) { reject(e); }
});

// uygulama açıldığında arka planda olanları sorar
addEventListener('pull', function (resolve) {
  resolve({ state: kvGet('kur.state', {}), rb: kvGet('kur.rb', null) });
});
