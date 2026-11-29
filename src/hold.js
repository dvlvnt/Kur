// Birikimlerim: elindeki para ve altın, ne kadara aldığın, bugünkü değeri ve kâr-zarar

import { animate } from 'motion';
import { Flap, fmt } from './flap.js';
import { createChart } from './chart.js';
import { CURRENCIES, quotes, series } from './data.js';
import { UNITS, KARAT, hasGrams, amountTxt, dateTxt } from './debt.js';

const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
const COLORS = ['#FFD23F', '#5BD38A', '#6FB6FF', '#FF8A5B', '#C08BFF', '#4FD1C5', '#F472B6', '#A3A3A3'];
const n2 = (v, d = 2) => (isFinite(v) ? v.toLocaleString('tr-TR', { minimumFractionDigits: d, maximumFractionDigits: d }) : '-');
const num = (s) => +String(s ?? '').replace(/\s/g, '').replace(/\.(?=\d{3}(\D|$))/g, '').replace(',', '.');
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const today = () => new Date().toISOString().slice(0, 10);
const code = (c) => (c === 'XAUG' ? 'Altın' : c === 'XAGG' ? 'Gümüş' : c);
const cname = (c) => CURRENCIES[c] || c;
const SYM = { TRY: '₺', EUR: '€', USD: '$', PLN: 'zł', GBP: '£' };

export function setupHold(ctx) {
  const { S, save, Q, $, SV, I, openSheet, tick, toast, pickCurrency } = ctx;
  if (!S.hold || typeof S.hold !== 'object') S.hold = { base: 'TRY', lots: [] };
  const H = S.hold;
  let open = false, chart = null, big = null, rates = {}, ratesAt = 0;

  const money = (v, d) => `${n2(v, d ?? (Math.abs(v) >= 1000 ? 0 : 2))} ${H.base === 'TRY' ? 'TL' : H.base}`;

  /* ---------- hesap ---------- */
  function assets() {
    const map = new Map();
    for (const l of H.lots) {
      if (!map.has(l.cur)) map.set(l.cur, { cur: l.cur, amt: 0, bought: 0, costAmt: 0, cost: 0, lots: [] });
      const a = map.get(l.cur);
      a.lots.push(l);
      if (l.kind === 'sell') a.amt -= l.amt;
      else { a.amt += l.amt; a.bought += l.amt; if (l.cost > 0) { a.costAmt += l.amt; a.cost += l.cost; } }
    }
    return [...map.values()].filter((a) => a.lots.length).sort((x, y) => (rates[y.cur] || 0) * y.amt - (rates[x.cur] || 0) * x.amt);
  }
  async function loadRates(force) {
    const curs = [...new Set(H.lots.map((l) => l.cur))].filter((c) => c !== H.base);
    if (!force && Date.now() - ratesAt < 5 * 60000 && curs.every((c) => rates[c])) return rates;
    const r = { [H.base]: 1 };
    const need = [];
    for (const c of curs) {
      const q = Q[`${c}/${H.base}`], iq = Q[`${H.base}/${c}`];
      if (q && Date.now() - (q.at || 0) < 10 * 60000) r[c] = q.v;
      else if (iq && Date.now() - (iq.at || 0) < 10 * 60000) r[c] = 1 / iq.v;
      else need.push({ id: c, b: c, q: H.base });
    }
    if (need.length) {
      try { const res = await quotes(need); for (const p of need) if (res[p.id]) r[p.id] = res[p.id].v; } catch { /* yok */ }
    }
    rates = { ...rates, ...r }; ratesAt = Date.now();
    return rates;
  }
  function totals() {
    let value = 0, cost = 0, known = 0, partial = false;
    const list = assets();
    for (const a of list) {
      const rate = rates[a.cur];
      if (rate == null) continue;
      const v = Math.max(0, a.amt) * rate;
      value += v;
      if (a.costAmt > 0) {
        const avg = a.cost / a.costAmt, remCost = avg * Math.max(0, a.amt);
        cost += remCost; known += v;
        if (a.costAmt < a.bought) partial = true;
      } else if (a.amt > 0) partial = true;
    }
    return { value, cost, known, pl: known - cost, partial, list };
  }

  /* ---------- ana ekran kartı ---------- */
  function renderCard() {
    const box = $('hold');
    if (!H.lots.length) {
      box.innerHTML = `<button class="hempty" id="hStart">${SV(I.plus, 20)}<span><b>Birikimlerini ekle</b><small>Euro, zloti, altın… toplam değerini ve kâr-zararını gör</small></span></button>`;
      $('hStart').onclick = () => { tick(false); lotEditor(); };
      return;
    }
    box.innerHTML = `<button class="hcard" id="hCard">
      <div class="hl"><b>Birikimlerim</b><small id="hPl"></small></div>
      <div class="hr"><span id="hVal"></span></div>
      <div class="hbar" id="hBar"></div>
    </button>`;
    const f = new Flap($('hVal'), 10);
    $('hCard').onclick = () => { tick(false); openPage(); };
    paintCard(f, true);
  }
  let cardFlap = null;
  async function paintCard(f, instant) {
    if (f) cardFlap = f;
    if (!cardFlap || !document.getElementById('hVal')) return;
    await loadRates();
    const t = totals();
    cardFlap.set(n2(t.value, 0), { instant });
    const pl = $('hPl');
    if (pl) {
      if (t.cost > 0) { pl.textContent = `${t.pl >= 0 ? '+' : '−'}${money(Math.abs(t.pl))} (${t.pl >= 0 ? '+' : '−'}%${n2(Math.abs(t.pl) / t.cost * 100)})`; pl.className = t.pl >= 0 ? 'up' : 'down'; }
      else { pl.textContent = `Toplam, ${H.base === 'TRY' ? 'TL' : H.base} olarak`; pl.className = ''; }
    }
    const bar = $('hBar');
    if (bar && t.value > 0) bar.innerHTML = t.list.map((a, i) => `<i style="flex:${(Math.max(0, a.amt) * (rates[a.cur] || 0) / t.value).toFixed(4)};background:${COLORS[i % COLORS.length]}"></i>`).join('');
  }

  /* ---------- varlık ekle ---------- */
  function lotEditor(ex, presetCur) {
    const l = ex ? { ...ex } : { id: uid(), kind: 'buy', cur: presetCur || 'EUR', qty: '', unit: 'g', karat: 24, cost: '', date: today(), note: '' };
    const isGold = () => l.cur === 'XAUG';
    openSheet(ex ? 'Kaydı düzenle' : 'Birikim ekle', `
      <div class="seg2" id="lKind"><button data-k="buy">Ekledim / aldım</button><button data-k="sell">Harcadım / sattım</button></div>
      <div class="form">
        <label>Ne<div class="fin"><button class="cur wide" id="lCur"></button></div></label>
        <div id="lGold">
          <div class="seg5" id="lUnit">${Object.entries(UNITS).map(([k, u]) => `<button data-u="${k}">${u.label}</button>`).join('')}</div>
        </div>
        <label>Miktar<div class="fin"><input id="lQty" inputmode="decimal" placeholder="1000" value="${l.qty === '' ? '' : String(l.qty).replace('.', ',')}"/><span class="unit" id="lQtyU"></span></div></label>
        <div class="seg4" id="lKarat">${[24, 22, 18, 14].map((k) => `<button data-k="${k}">${k} ayar</button>`).join('')}</div>
        <label id="lCostL"><span id="lCostT"></span><div class="fin"><input id="lCost" inputmode="decimal" placeholder="İsteğe bağlı" value="${l.cost === '' || l.cost == null ? '' : n2(l.cost, 0)}"/><span class="unit">${H.base === 'TRY' ? 'TL' : esc(H.base)}</span></div></label>
        <label>Tarih<div class="fin"><input id="lDate" type="date" value="${esc(l.date)}"/></div></label>
        <label>Not<div class="fin"><input id="lNote" maxlength="60" placeholder="Örneğin: maaştan, kasadaki" value="${esc(l.note)}"/></div></label>
      </div>
      <div class="sres" id="lPrev"></div>
      <button class="btn primary wide" id="lSave">Kaydet</button>
      ${ex ? '<button class="btn link wide" id="lDel">Bu kaydı sil</button>' : ''}`, (sh, close) => {
      const q = (s) => sh.querySelector(s);
      const paint = () => {
        sh.querySelectorAll('#lKind button').forEach((b) => b.classList.toggle('sel', b.dataset.k === l.kind));
        sh.querySelectorAll('#lUnit button').forEach((b) => b.classList.toggle('sel', b.dataset.u === l.unit));
        sh.querySelectorAll('#lKarat button').forEach((b) => b.classList.toggle('sel', +b.dataset.k === l.karat));
        q('#lCur').innerHTML = `<b>${esc(code(l.cur))}</b><span>${esc(cname(l.cur))}</span>`;
        q('#lGold').hidden = !isGold();
        q('#lKarat').hidden = !isGold() || l.unit !== 'g';
        q('#lQtyU').textContent = isGold() ? (l.unit === 'g' ? 'gr' : 'adet') : code(l.cur);
        q('#lCostT').textContent = l.kind === 'sell' ? 'Karşılığında aldığın (isteğe bağlı)' : 'Ne kadar ödedin? (toplam, isteğe bağlı)';
        q('#lCostL').hidden = l.kind === 'sell';
        prev();
      };
      const amtOf = () => { const v = num(q('#lQty').value); return v > 0 ? (isGold() ? hasGrams(v, l.unit, l.karat) : v) : 0; };
      const prev = async () => {
        const amt = amtOf(), cost = num(q('#lCost').value);
        if (!(amt > 0)) { q('#lPrev').innerHTML = ''; return; }
        await loadRates();
        const r = rates[l.cur];
        let h = '';
        if (isGold()) h += `<div><span>Saf altın karşılığı</span><b>${n2(amt, 3)} gr</b></div>`;
        if (r) h += `<div><span>Bugünkü değeri</span><b>${money(amt * r)}</b></div>`;
        if (cost > 0 && l.kind !== 'sell') {
          h += `<div><span>Aldığın kur</span><b>${fmt(cost / amt)}</b></div>`;
          if (r) { const pl = amt * r - cost; h += `<div class="big ${pl >= 0 ? 'up' : 'down'}"><span>${pl >= 0 ? 'Kârın' : 'Zararın'}</span><b>${money(Math.abs(pl))} <small>%${n2(Math.abs(pl) / cost * 100)}</small></b></div>`; }
        }
        q('#lPrev').innerHTML = h;
      };
      q('#lKind').onclick = (e) => { const b = e.target.closest('[data-k]'); if (!b) return; l.kind = b.dataset.k; tick(false); paint(); };
      q('#lUnit').onclick = (e) => { const b = e.target.closest('[data-u]'); if (!b) return; l.unit = b.dataset.u; if (l.unit !== 'g') l.karat = 22; tick(false); paint(); };
      q('#lKarat').onclick = (e) => { const b = e.target.closest('[data-k]'); if (!b) return; l.karat = +b.dataset.k; tick(false); paint(); };
      q('#lCur').onclick = (e) => { e.preventDefault(); pickCurrency('Ne ekliyorsun?', l.cur, (c) => { l.cur = c; if (c === 'XAUG') { l.unit = 'g'; l.karat = 24; } paint(); }); };
      ['#lQty', '#lCost'].forEach((s) => q(s).addEventListener('input', prev));
      q('#lSave').onclick = () => {
        const v = num(q('#lQty').value);
        if (!(v > 0)) { toast('Miktarı yaz'); return; }
        const cost = num(q('#lCost').value);
        const rec = { id: l.id, kind: l.kind, cur: l.cur, qty: v, unit: isGold() ? l.unit : '', karat: isGold() ? l.karat : 0, amt: amtOf(), cost: l.kind === 'sell' ? null : (cost > 0 ? cost : null), date: q('#lDate').value || today(), note: q('#lNote').value.trim() };
        H.lots = ex ? H.lots.map((x) => (x.id === rec.id ? rec : x)) : [...H.lots, rec];
        H.lots.sort((a, b) => a.date.localeCompare(b.date));
        save(); tick(true); close();
        renderCard(); if (open) renderPage();
        toast(ex ? 'Kayıt güncellendi' : 'Birikim eklendi');
      };
      const del = q('#lDel');
      if (del) del.onclick = () => {
        if (!del.dataset.sure) { del.dataset.sure = 1; del.textContent = 'Silmek için tekrar dokun'; del.classList.add('danger'); return; }
        H.lots = H.lots.filter((x) => x.id !== l.id); save(); close(); renderCard(); if (open) { if (H.lots.length) renderPage(); else closePage(); } toast('Kayıt silindi');
      };
      paint();
    });
  }

  /* ---------- sayfa ---------- */
  function openPage() {
    open = true;
    const el = $('detail');
    el.hidden = false;
    renderPage(true);
    if (!reduced) {
      animate(el, { transform: ['translateX(100%)', 'translateX(0%)'] }, { type: 'spring', stiffness: 260, damping: 32 });
      animate($('home'), { transform: ['translateX(0%)', 'translateX(-22%)'], opacity: [1, 0.4] }, { duration: 0.35 });
    }
    history.pushState({ d: 1 }, '');
  }
  function closePage(fromPop) {
    if (!open) return false;
    open = false;
    const el = $('detail');
    const done = () => { el.hidden = true; el.innerHTML = ''; chart = null; };
    if (reduced) { done(); $('home').style.transform = ''; $('home').style.opacity = ''; }
    else {
      animate(el, { transform: 'translateX(100%)' }, { duration: 0.28, ease: [0.4, 0, 1, 1] }).then(done);
      animate($('home'), { transform: 'translateX(0%)', opacity: 1 }, { duration: 0.32 });
    }
    if (fromPop !== true && history.state && history.state.d) history.back();
    return true;
  }
  async function renderPage(first) {
    const el = $('detail');
    el.innerHTML = `
      <header class="dtop">
        <button class="ib" id="hBack" aria-label="Geri">${SV(I.back, 24, 2)}</button>
        <div class="dt"><b>Birikimlerim</b><small>Toplam değer, ${H.base === 'TRY' ? 'Türk lirası' : esc(cname(H.base))} olarak</small></div>
        <button class="ib" id="hAdd" aria-label="Ekle">${SV(I.plus, 24, 2)}</button>
      </header>
      <div class="dprice"><span id="hBig"></span></div>
      <p class="dchg" id="hSub"></p>
      <div class="alloc" id="hAlloc"></div>
      <div class="chartwrap short" id="hChart"><div class="cload" id="hLoad">Grafik yükleniyor</div></div>
      <p class="cnote" id="hNote"></p>
      <div class="insight" id="hIns" hidden></div>
      <section class="dsec"><div class="dsh"><h3>Varlıklar</h3><button class="link" id="hAdd2">Ekle</button></div><div id="hList"></div></section>
      <section class="dsec"><div class="dsh"><h3>Para birimi</h3></div>
        <div class="seg4" id="hBase">${['TRY', 'EUR', 'PLN', 'USD'].map((c) => `<button data-c="${c}" class="${H.base === c ? 'sel' : ''}">${c === 'TRY' ? 'TL' : c}</button>`).join('')}</div>
      </section>
      <p class="fine pad">Kâr-zarar, ödediğin tutarı yazdığın kayıtlara göre hesaplanır. Harcadığın ya da sattığın miktar, ortalama alış maliyetiyle düşülür.</p>`;
    $('hBack').onclick = () => closePage();
    $('hAdd').onclick = $('hAdd2').onclick = () => { tick(false); lotEditor(); };
    $('hBase').onclick = async (e) => {
      const b = e.target.closest('[data-c]'); if (!b || b.dataset.c === H.base) return;
      tick(true); H.base = b.dataset.c; save(); rates = {}; ratesAt = 0; renderPage(); renderCard();
    };
    big = new Flap($('hBig'), 11);
    await loadRates();
    if (!open) return;
    const t = totals();
    first ? big.reveal(n2(t.value, 0)) : big.set(n2(t.value, 0), { instant: true });
    $('hSub').innerHTML = t.cost > 0
      ? `<span class="${t.pl >= 0 ? 'up' : 'down'}">${t.pl >= 0 ? '+' : '−'}${money(Math.abs(t.pl))} (${t.pl >= 0 ? '+' : '−'}%${n2(Math.abs(t.pl) / t.cost * 100)})</span> ${t.partial ? 'ödediğini yazdığın kayıtlarda' : 'toplam kâr-zarar'}`
      : 'Ne kadar ödediğini yazarsan kâr-zararı da gösteririm';
    // dağılım
    $('hAlloc').innerHTML = t.value > 0 ? `<div class="abar">${t.list.map((a, i) => `<i style="flex:${(Math.max(0, a.amt) * (rates[a.cur] || 0) / t.value).toFixed(4)};background:${COLORS[i % COLORS.length]}"></i>`).join('')}</div>
      <div class="alegend">${t.list.map((a, i) => { const share = Math.max(0, a.amt) * (rates[a.cur] || 0) / t.value * 100; return share >= 0.5 ? `<span><i style="background:${COLORS[i % COLORS.length]}"></i>${esc(code(a.cur))} %${n2(share, 0)}</span>` : ''; }).join('')}</div>` : '';
    // varlık listesi
    $('hList').innerHTML = t.list.map((a, i) => {
      const r = rates[a.cur], v = r != null ? Math.max(0, a.amt) * r : null;
      const pl = a.costAmt > 0 && v != null ? v - a.cost / a.costAmt * Math.max(0, a.amt) : null;
      const amtTxt = a.cur === 'XAUG' ? `${n2(a.amt, 3)} gr saf altın` : `${n2(a.amt, 2)} ${code(a.cur)}`;
      return `<div class="hasset" data-cur="${a.cur}">
        <button class="hah"><i style="background:${COLORS[i % COLORS.length]}"></i><div><b>${esc(cname(a.cur))}</b><small>${esc(amtTxt)}</small></div>
          <div class="har"><b>${v != null ? esc(money(v)) : '-'}</b>${pl != null ? `<small class="${pl >= 0 ? 'up' : 'down'}">${pl >= 0 ? '+' : '−'}${esc(money(Math.abs(pl)))}</small>` : ''}</div></button>
        <div class="hlots" hidden>${a.lots.slice().reverse().map((l) => `
          <button class="hlot" data-id="${l.id}"><span class="${l.kind === 'sell' ? 'down' : 'up'}">${l.kind === 'sell' ? '−' : '+'}</span>
            <div><b>${esc(l.cur === 'XAUG' ? amountTxt(l.qty, l.unit || 'g', l.karat || 24) : `${n2(l.qty)} ${code(l.cur)}`)}</b><small>${esc(dateTxt(l.date))}${l.cost ? ` · ${esc(money(l.cost))} ödendi, kur ${fmt(l.cost / l.amt)}` : ''}${l.note ? ` · ${esc(l.note)}` : ''}</small></div></button>`).join('')}
          <button class="link addlot" data-cur="${a.cur}">${esc(code(a.cur))} ekle ya da çıkar</button>
        </div>
      </div>`;
    }).join('');
    $('hList').querySelectorAll('.hah').forEach((b) => b.onclick = () => {
      tick(false);
      const box = b.nextElementSibling; box.hidden = !box.hidden;
      if (!box.hidden && !reduced) animate(box, { opacity: [0, 1], transform: ['translateY(-6px)', 'translateY(0)'] }, { duration: 0.2 });
    });
    $('hList').querySelectorAll('.hlot').forEach((b) => b.onclick = () => { tick(false); const l = H.lots.find((x) => x.id === b.dataset.id); if (l) lotEditor(l); });
    $('hList').querySelectorAll('.addlot').forEach((b) => b.onclick = () => { tick(false); lotEditor(null, b.dataset.cur); });
    drawHistory(t);
  }

  // toplam değerin geçmişi ve son 30 günün özeti
  async function drawHistory(t) {
    const first = H.lots[0]?.date || today();
    const days = Math.max(31, (Date.now() - Date.parse(first)) / 864e5 + 2);
    const rid = days <= 31 ? '1A' : days <= 92 ? '3A' : days <= 366 ? '1Y' : '5Y';
    const curs = [...new Set(H.lots.map((l) => l.cur))];
    const sers = {};
    await Promise.all(curs.map(async (c) => {
      if (c === H.base) { sers[c] = null; return; }
      try { sers[c] = (await series({ id: `${c}/${H.base}`, b: c, q: H.base }, rid)).pts; } catch { sers[c] = []; }
    }));
    if (!open) return;
    const timeline = [...new Set(Object.values(sers).filter(Boolean).flatMap((s) => s.map((p) => p.t)))].sort((a, b) => a - b);
    const t0 = Date.parse(first);
    const at = (s, ts) => { if (!s) return 1; let v = null; for (const p of s) { if (p.t <= ts) v = p.v; else break; } return v ?? s[0]?.v; };
    const pts = [];
    for (const ts of timeline) {
      if (ts < t0) continue;
      let v = 0;
      for (const c of curs) {
        let amt = 0;
        for (const l of H.lots) if (l.cur === c && Date.parse(l.date) <= ts) amt += l.kind === 'sell' ? -l.amt : l.amt;
        if (amt > 0) v += amt * (at(sers[c], ts) || 0);
      }
      if (v > 0 || pts.length) pts.push({ t: ts, v });
    }
    if (t.value) pts.push({ t: Date.now(), v: t.value });
    chart = createChart($('hChart'), { tick: () => tick(false) });
    if (pts.length < 2) { $('hLoad').textContent = 'Grafik için biraz zaman geçmesi gerekiyor'; }
    else {
      $('hLoad').hidden = true;
      chart.set(pts, rid === '5Y' ? '1Y' : rid);
      if (t.cost > 0) chart.alarms([{ id: 'ref', type: 'ref', value: t.cost, active: true, label: `Ödediğin ${money(t.cost)}` }]);
      chart.marks(H.lots.map((l) => ({ t: Date.parse(l.date) })));
    }
    // son 30 günde hangi varlık ne kazandırdı
    const since = Date.now() - 30 * 864e5;
    const contrib = [];
    for (const c of curs) {
      const s = sers[c]; if (!s || !s.length) continue;
      const a = t.list.find((x) => x.cur === c); if (!a || a.amt <= 0) continue;
      const r0 = at(s, since), r1 = rates[c];
      if (r0 && r1) contrib.push({ c, d: a.amt * (r1 - r0) });
    }
    contrib.sort((a, b) => Math.abs(b.d) - Math.abs(a.d));
    const ins = $('hIns');
    if (ins && contrib.length && Math.abs(contrib[0].d) >= 1) {
      ins.hidden = false;
      ins.innerHTML = `<b>Son 30 günde kurlardan gelen değişim</b>${contrib.slice(0, 3).map((x) => `<span><span>${esc(x.c === 'XAUG' ? 'Altın' : cname(x.c))}</span><em class="${x.d >= 0 ? 'up' : 'down'}">${x.d >= 0 ? '+' : '−'}${esc(money(Math.abs(x.d)))}</em></span>`).join('')}`;
    }
  }

  return { renderCard, paintCard: () => paintCard(null, false), isOpen: () => open, close: closePage, lotEditor };
}
