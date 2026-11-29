// Altın borcu: altın olarak alınan borcun bugünkü TL karşılığı, ödemeler ve kalan

import { animate } from 'motion';
import { Flap, fmt } from './flap.js';
import { createChart } from './chart.js';
import { quotes, series } from './data.js';

const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
export const KARAT = { 24: 0.995, 22: 0.916, 18: 0.75, 14: 0.585 };
// adetli altınlar: gram ve ayar
export const UNITS = {
  g: { label: 'Gram', short: 'gr' },
  ceyrek: { label: 'Çeyrek', short: 'çeyrek', g: 1.75, k: 22 },
  yarim: { label: 'Yarım', short: 'yarım', g: 3.5, k: 22 },
  tam: { label: 'Tam', short: 'tam', g: 7.0, k: 22 },
  ata: { label: 'Ata', short: 'Ata', g: 7.216, k: 22 },
};
const MON = ['Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran', 'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık'];
export const dateTxt = (s) => { const d = new Date(s); return `${d.getDate()} ${MON[d.getMonth()]} ${d.getFullYear()}`; };
const n2 = (v, d = 2) => (isFinite(v) ? v.toLocaleString('tr-TR', { minimumFractionDigits: d, maximumFractionDigits: d }) : '-');
const tl = (v) => `${n2(v, Math.abs(v) >= 1000 ? 0 : 2)} TL`;
const num = (s) => +String(s ?? '').replace(/\s/g, '').replace(/\.(?=\d{3}(\D|$))/g, '').replace(',', '.');
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const today = () => new Date().toISOString().slice(0, 10);

// miktarı has (saf) altın gramına çevir
export function hasGrams(qty, unit, karat) {
  const u = UNITS[unit] || UNITS.g;
  const grams = u.g ? qty * u.g : qty;
  const k = u.g ? u.k : karat;
  return grams * (KARAT[k] || 1);
}
export function amountTxt(qty, unit, karat) {
  const u = UNITS[unit] || UNITS.g;
  return unit === 'g' ? `${n2(qty)} gr ${karat} ayar` : `${n2(qty, qty % 1 ? 2 : 0)} ${u.short}`;
}
// kalan has gram
export function remaining(d) {
  let has = hasGrams(d.qty, d.unit, d.karat);
  for (const p of d.payments || []) has -= p.has;
  return Math.max(0, has);
}

const GOLD = { id: 'XAUG/TRY', b: 'XAUG', q: 'TRY' };

export function setupDebts(ctx) {
  const { S, save, Q, $, SV, I, openSheet, tick, toast, syncAll, alarmEditor, alarmsInto, target, checkAlarms, debtQuotes } = ctx;
  if (!Array.isArray(S.debts)) S.debts = [];
  let open = null, chart = null, big = null;

  async function goldPrice() {
    if (Q[GOLD.id]) return Q[GOLD.id].v;
    try { const r = await quotes([GOLD]); if (r[GOLD.id]) { Q[GOLD.id] = { ...r[GOLD.id], at: Date.now() }; return r[GOLD.id].v; } } catch { /* yok */ }
    return null;
  }
  // geçmiş bir günün 24 ayar gram fiyatı
  async function goldOn(date) {
    if (date >= today()) return goldPrice();
    const days = (Date.now() - Date.parse(date)) / 864e5;
    const rid = days <= 30 ? '1A' : days <= 90 ? '3A' : days <= 365 ? '1Y' : '5Y';
    try {
      const { pts } = await series(GOLD, rid);
      const t = Date.parse(date);
      let best = null;
      for (const p of pts) if (!best || Math.abs(p.t - t) < Math.abs(best.t - t)) best = p;
      return best ? best.v : null;
    } catch { return null; }
  }

  /* ---------- ana ekrandaki kartlar ---------- */
  function renderCards() {
    const box = $('debts');
    if (!S.debts.length) { box.innerHTML = ''; box.hidden = true; return; }
    box.hidden = false;
    box.innerHTML = `<div class="dhead"><h3>Altın borçların</h3></div>${S.debts.map((d) => `
      <button class="dcard ${remaining(d) < 0.005 ? 'paid' : ''}" data-id="${d.id}">
        <div class="dl"><b>${esc(d.who || 'Altın borcu')}</b><small>${esc(amountTxt(d.qty, d.unit, d.karat))} · ${esc(dateTxt(d.date))}</small></div>
        <div class="dr"><span class="dval"></span><small class="ddiff"></small></div>
        ${remaining(d) < 0.005 ? '<span class="stamp">ÖDENDİ</span>' : ''}
      </button>`).join('')}`;
    box.querySelectorAll('.dcard').forEach((el) => {
      const d = S.debts.find((x) => x.id === el.dataset.id);
      el._flap = new Flap(el.querySelector('.dval'), 9);
      el.onclick = () => { tick(false); openDebt(d); };
    });
    paintCards(true);
  }
  async function paintCards(instant) {
    const g = await goldPrice();
    if (g) checkAlarms(debtQuotes());
    document.querySelectorAll('#debts .dcard').forEach((el) => {
      const d = S.debts.find((x) => x.id === el.dataset.id);
      if (!d || !el._flap) return;
      const rem = remaining(d);
      if (!g) { el._flap.set('-', { instant }); return; }
      const now = rem * g;
      el._flap.set(rem < 0.005 ? '0' : n2(now, 0), { instant });
      const full = hasGrams(d.qty, d.unit, d.karat) * g, diff = full - d.recv;
      const df = el.querySelector('.ddiff');
      df.textContent = rem < 0.005 ? 'Borç kapandı' : `${diff >= 0 ? '+' : '−'}${tl(Math.abs(diff))} aldığına göre`;
      df.className = `ddiff ${rem < 0.005 ? '' : diff > 0 ? 'down' : 'up'}`;
    });
  }

  /* ---------- borç ekle / düzenle ---------- */
  function editor(ex) {
    const d = ex ? { ...ex } : { id: uid(), who: '', date: today(), qty: '', unit: 'g', karat: 22, recv: '', note: '', payments: [] };
    openSheet(ex ? 'Borcu düzenle' : 'Altın borcu ekle', `
      <div class="form">
        <label>Kimden aldın<div class="fin"><input id="dWho" maxlength="40" placeholder="İsim (isteğe bağlı)" value="${esc(d.who)}"/></div></label>
        <label>Tarih<div class="fin"><input id="dDate" type="date" value="${esc(d.date)}"/></div></label>
        <div class="flab">Altın</div>
        <div class="seg5" id="dUnit">${Object.entries(UNITS).map(([k, u]) => `<button data-u="${k}">${u.label}</button>`).join('')}</div>
        <div class="fin"><input id="dQty" inputmode="decimal" placeholder="31,25" value="${d.qty === '' ? '' : String(d.qty).replace('.', ',')}"/><span class="unit" id="dQtyU">gr</span></div>
        <div class="seg4" id="dKarat">${[24, 22, 18, 14].map((k) => `<button data-k="${k}">${k} ayar</button>`).join('')}</div>
        <label>Sana gönderilen para<div class="fin"><input id="dRecv" inputmode="decimal" placeholder="200.000" value="${d.recv === '' ? '' : n2(d.recv, 0)}"/><span class="unit">TL</span></div></label>
        <label>Not<div class="fin"><input id="dNote" maxlength="80" placeholder="İsteğe bağlı" value="${esc(d.note)}"/></div></label>
      </div>
      <div class="sres" id="dPrev"></div>
      <button class="btn primary wide" id="dSave">${ex ? 'Kaydet' : 'Borcu ekle'}</button>
      ${ex ? '<button class="btn link wide" id="dDel">Bu borcu sil</button>' : ''}`, (sh, close) => {
      const q = (s) => sh.querySelector(s);
      const paint = () => {
        sh.querySelectorAll('#dUnit button').forEach((b) => b.classList.toggle('sel', b.dataset.u === d.unit));
        sh.querySelectorAll('#dKarat button').forEach((b) => b.classList.toggle('sel', +b.dataset.k === d.karat));
        q('#dKarat').hidden = d.unit !== 'g';
        q('#dQtyU').textContent = d.unit === 'g' ? 'gr' : 'adet';
        preview();
      };
      let gNow = null;
      const preview = async () => {
        const qty = num(q('#dQty').value), recv = num(q('#dRecv').value);
        if (!(qty > 0)) { q('#dPrev').innerHTML = ''; return; }
        const has = hasGrams(qty, d.unit, d.karat);
        let h = `<div><span>Saf altın karşılığı</span><b>${n2(has, 3)} gr</b></div>`;
        if (recv > 0) {
          const grams = d.unit === 'g' ? qty : qty * UNITS[d.unit].g;
          h += `<div><span>O gün gram fiyatı (${d.unit === 'g' ? d.karat : 22} ayar)</span><b>${tl(recv / grams)}</b></div>`;
          h += `<div><span>24 ayar karşılığı</span><b>${tl(recv / has)}</b></div>`;
        }
        if (gNow == null) gNow = await goldPrice();
        if (gNow) {
          h += `<div class="big"><span>Bugünkü karşılığı</span><b>${tl(has * gNow)}</b></div>`;
          if (recv > 0) { const df = has * gNow - recv; h += `<div><span>Fark</span><b class="${df > 0 ? 'down' : 'up'}">${df >= 0 ? '+' : '−'}${tl(Math.abs(df))} (%${n2(Math.abs(df) / recv * 100)})</b></div>`; }
        }
        q('#dPrev').innerHTML = h;
      };
      q('#dUnit').onclick = (e) => { const b = e.target.closest('[data-u]'); if (!b) return; d.unit = b.dataset.u; tick(false); paint(); };
      q('#dKarat').onclick = (e) => { const b = e.target.closest('[data-k]'); if (!b) return; d.karat = +b.dataset.k; tick(false); paint(); };
      q('#dQty').addEventListener('input', preview);
      q('#dRecv').addEventListener('input', preview);
      q('#dSave').onclick = () => {
        const qty = num(q('#dQty').value), recv = num(q('#dRecv').value);
        if (!(qty > 0)) { toast('Altın miktarını yaz'); return; }
        if (!(recv > 0)) { toast('Sana gönderilen tutarı yaz'); return; }
        Object.assign(d, { who: q('#dWho').value.trim(), date: q('#dDate').value || today(), qty, recv, note: q('#dNote').value.trim() });
        S.debts = ex ? S.debts.map((x) => (x.id === d.id ? d : x)) : [d, ...S.debts];
        save(); syncAll(); tick(true); close();
        renderCards();
        if (open && open.id === d.id) { open = d; renderDebt(); }
        toast(ex ? 'Borç güncellendi' : 'Borç eklendi');
      };
      const del = q('#dDel');
      if (del) del.onclick = () => {
        if (!confirmTwice(del)) return;
        S.debts = S.debts.filter((x) => x.id !== d.id); S.alarms = S.alarms.filter((a) => a.pair !== `debt:${d.id}`); save(); syncAll(); close(); closeDebt(); renderCards(); toast('Borç silindi');
      };
      paint();
    });
  }
  // yanlışlıkla silmeyi önlemek için iki dokunuş
  function confirmTwice(btn) {
    if (btn.dataset.sure) return true;
    btn.dataset.sure = '1'; btn.textContent = 'Silmek için tekrar dokun'; btn.classList.add('danger');
    setTimeout(() => { if (btn.isConnected) { delete btn.dataset.sure; btn.textContent = 'Bu borcu sil'; btn.classList.remove('danger'); } }, 3000);
    return false;
  }

  /* ---------- ödeme ---------- */
  function payment(d) {
    const p = { id: uid(), date: today(), kind: 'gold', qty: '', unit: 'g', karat: d.unit === 'g' ? d.karat : 22, tl: '', price: null };
    openSheet('Ödeme ekle', `
      <div class="seg2" id="pKind"><button data-k="gold">Altın verdim</button><button data-k="tl">Para verdim</button></div>
      <div class="form">
        <label>Tarih<div class="fin"><input id="pDate" type="date" value="${p.date}"/></div></label>
        <div id="pGold">
          <div class="seg5" id="pUnit">${Object.entries(UNITS).map(([k, u]) => `<button data-u="${k}">${u.label}</button>`).join('')}</div>
          <div class="fin"><input id="pQty" inputmode="decimal" placeholder="10"/><span class="unit" id="pQtyU">gr</span></div>
          <div class="seg4" id="pKarat">${[24, 22, 18, 14].map((k) => `<button data-k="${k}">${k} ayar</button>`).join('')}</div>
        </div>
        <div id="pTl">
          <div class="fin"><input id="pAmt" inputmode="decimal" placeholder="50.000"/><span class="unit">TL</span></div>
          <label>O gün 24 ayar gram fiyatı<div class="fin"><input id="pPrice" inputmode="decimal" placeholder="Yükleniyor"/><span class="unit">TL</span></div></label>
        </div>
      </div>
      <div class="sres" id="pPrev"></div>
      <button class="btn primary wide" id="pSave">Ödemeyi kaydet</button>`, (sh, close) => {
      const q = (s) => sh.querySelector(s);
      const loadPrice = async () => {
        q('#pPrice').value = ''; q('#pPrice').placeholder = 'Yükleniyor';
        const v = await goldOn(p.date);
        if (v) { p.price = v; q('#pPrice').value = n2(v, 2); } else q('#pPrice').placeholder = 'Elle yaz';
        prev();
      };
      const paint = () => {
        sh.querySelectorAll('#pKind button').forEach((b) => b.classList.toggle('sel', b.dataset.k === p.kind));
        sh.querySelectorAll('#pUnit button').forEach((b) => b.classList.toggle('sel', b.dataset.u === p.unit));
        sh.querySelectorAll('#pKarat button').forEach((b) => b.classList.toggle('sel', +b.dataset.k === p.karat));
        q('#pGold').hidden = p.kind !== 'gold'; q('#pTl').hidden = p.kind !== 'tl';
        q('#pKarat').hidden = p.unit !== 'g';
        q('#pQtyU').textContent = p.unit === 'g' ? 'gr' : 'adet';
        prev();
      };
      const hasOf = () => {
        if (p.kind === 'gold') { const v = num(q('#pQty').value); return v > 0 ? hasGrams(v, p.unit, p.karat) : 0; }
        const a = num(q('#pAmt').value), pr = num(q('#pPrice').value) || p.price;
        return a > 0 && pr > 0 ? a / pr : 0;
      };
      const prev = () => {
        const h = hasOf(), rem = remaining(d);
        q('#pPrev').innerHTML = h > 0 ? `<div><span>Düşülecek saf altın</span><b>${n2(h, 3)} gr</b></div><div class="big"><span>Kalan borç</span><b>${n2(Math.max(0, rem - h), 3)} gr</b></div>` : '';
      };
      q('#pKind').onclick = (e) => { const b = e.target.closest('[data-k]'); if (!b) return; p.kind = b.dataset.k; tick(false); paint(); if (p.kind === 'tl' && !p.price) loadPrice(); };
      q('#pUnit').onclick = (e) => { const b = e.target.closest('[data-u]'); if (!b) return; p.unit = b.dataset.u; tick(false); paint(); };
      q('#pKarat').onclick = (e) => { const b = e.target.closest('[data-k]'); if (!b) return; p.karat = +b.dataset.k; tick(false); paint(); };
      q('#pDate').onchange = (e) => { p.date = e.target.value || today(); p.price = null; if (p.kind === 'tl') loadPrice(); };
      ['#pQty', '#pAmt', '#pPrice'].forEach((s) => q(s).addEventListener('input', prev));
      q('#pSave').onclick = () => {
        const h = hasOf();
        if (!(h > 0)) { toast(p.kind === 'gold' ? 'Altın miktarını yaz' : 'Tutarı ve gram fiyatını yaz'); return; }
        const rec = { id: p.id, date: p.date, kind: p.kind, has: h };
        if (p.kind === 'gold') Object.assign(rec, { qty: num(q('#pQty').value), unit: p.unit, karat: p.karat });
        else Object.assign(rec, { tl: num(q('#pAmt').value), price: num(q('#pPrice').value) || p.price });
        d.payments = [...(d.payments || []), rec].sort((a, b) => a.date.localeCompare(b.date));
        save(); syncAll(); tick(true); close();
        renderCards(); renderDebt();
        if (remaining(d) < 0.005) setTimeout(() => stampAnim(), 400);
        toast('Ödeme kaydedildi');
      };
      paint();
    });
  }

  /* ---------- borç sayfası ---------- */
  function openDebt(d) {
    open = d;
    const el = $('detail');
    el.hidden = false;
    renderDebt(true);
    if (!reduced) {
      animate(el, { transform: ['translateX(100%)', 'translateX(0%)'] }, { type: 'spring', stiffness: 260, damping: 32 });
      animate($('home'), { transform: ['translateX(0%)', 'translateX(-22%)'], opacity: [1, 0.4] }, { duration: 0.35 });
    }
    history.pushState({ d: 1 }, '');
  }
  function closeDebt(fromPop) {
    if (!open) return false;
    open = null;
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
  async function renderDebt(first) {
    const d = open; if (!d) return;
    const el = $('detail');
    const rem = remaining(d), paid = rem < 0.005;
    el.innerHTML = `
      <header class="dtop">
        <button class="ib" id="gBack" aria-label="Geri">${SV(I.back, 24, 2)}</button>
        <div class="dt"><b>${esc(d.who || 'Altın borcu')}</b><small>${esc(amountTxt(d.qty, d.unit, d.karat))} · ${esc(dateTxt(d.date))}</small></div>
        ${paid ? '' : `<button class="ib" id="gBell" aria-label="Alarm kur">${SV(I.bell)}</button>`}
        <button class="ib" id="gEdit" aria-label="Düzenle">${SV('<path d="M4 20h4L19 9l-4-4L4 16z"/><path d="M14 6l4 4"/>')}</button>
      </header>
      <div class="dprice gold"><span id="gBig"></span>${paid ? '<span class="stamp big" id="gStamp">ÖDENDİ</span>' : ''}</div>
      <p class="dchg" id="gSub">${paid ? 'Borç kapandı' : `Bugün ödemen gereken yaklaşık tutar · kalan ${n2(rem, 3)} gr saf altın`}</p>
      <div class="chartwrap short" id="gChart"><div class="cload" id="gLoad">Grafik yükleniyor</div></div>
      <p class="cnote" id="gNote"></p>
      <div class="dinfo" id="gInfo"></div>
      ${paid ? '' : `<section class="dsec">
        <div class="dsh"><h3>Alarmlar</h3><button class="link" id="gAlarm">Alarm ekle</button></div>
        <div id="gAlarms"></div>
      </section>`}
      <section class="dsec">
        <div class="dsh"><h3>Ödemeler</h3>${paid ? '' : '<button class="link" id="gPay">Ödeme ekle</button>'}</div>
        <div id="gPays">${(d.payments || []).length ? d.payments.slice().reverse().map((p) => `
          <div class="srow" data-id="${p.id}"><div><b>${p.kind === 'gold' ? esc(amountTxt(p.qty, p.unit, p.karat)) : esc(tl(p.tl))}</b><small>${esc(dateTxt(p.date))}${p.kind === 'tl' ? ` · gram ${esc(tl(p.price))}` : ''}</small></div><span>−${n2(p.has, 3)} gr</span><button class="ib sm pdel" aria-label="Sil">${SV(I.trash, 16)}</button></div>`).join('') : '<p class="empty">Henüz ödeme yok.</p>'}</div>
      </section>
      ${d.note ? `<p class="fine pad">${esc(d.note)}</p>` : ''}
      <p class="fine pad">Hesap, piyasadaki has altın fiyatıyla yapılır. Kuyumcunun alış-satış ve işçilik farkı nedeniyle gerçek tutar biraz farklı olabilir.</p>`;
    $('gBack').onclick = () => closeDebt();
    $('gEdit').onclick = () => { tick(false); editor(d); };
    const pay = $('gPay'); if (pay) pay.onclick = () => { tick(false); payment(d); };
    const addAlarm = () => { tick(false); debtQuotes(); alarmEditor(target(`debt:${d.id}`)); };
    if ($('gAlarm')) $('gAlarm').onclick = addAlarm;
    if ($('gBell')) $('gBell').onclick = addAlarm;
    refreshAlarms();
    el.querySelectorAll('.pdel').forEach((b) => b.onclick = () => {
      const id = b.closest('.srow').dataset.id;
      if (!b.dataset.sure) { b.dataset.sure = 1; b.classList.add('danger'); tick(true); toast('Silmek için tekrar dokun'); setTimeout(() => { delete b.dataset.sure; b.classList.remove('danger'); }, 2500); return; }
      d.payments = d.payments.filter((p) => p.id !== id); save(); syncAll(); renderCards(); renderDebt();
    });
    big = new Flap($('gBig'), 10);
    const g = await goldPrice();
    if (open !== d) return;
    if (g) { const v = paid ? '0' : n2(rem * g, 0); first ? big.reveal(v) : big.set(v, { instant: true }); }
    else big.set('-', { instant: true });
    // bilgi satırları
    const has0 = hasGrams(d.qty, d.unit, d.karat), grams = d.unit === 'g' ? d.qty : d.qty * UNITS[d.unit].g, k = d.unit === 'g' ? d.karat : 22;
    const full = g ? has0 * g : null, diff = full != null ? full - d.recv : null;
    $('gInfo').innerHTML = `
      <div><span>Sana gönderilen</span><b>${tl(d.recv)}</b></div>
      <div><span>O gün gram (${k} ayar)</span><b>${tl(d.recv / grams)}</b></div>
      <div><span>Bugün gram (${k} ayar)</span><b>${g ? tl(g * KARAT[k]) : '-'}</b></div>
      <div><span>Altının bugünkü değeri</span><b>${full != null ? tl(full) : '-'}</b></div>
      ${diff != null ? `<div class="wide ${diff > 0 ? 'down' : 'up'}"><span>${diff > 0 ? 'Aldığından fazla' : 'Aldığından az'}</span><b>${tl(Math.abs(diff))} <small>%${n2(Math.abs(diff) / d.recv * 100)}</small></b></div>` : ''}`;
    // grafik: borcun TL karşılığı, alındığı günden bugüne
    const days = (Date.now() - Date.parse(d.date)) / 864e5;
    const rid = days <= 30 ? '1A' : days <= 90 ? '3A' : days <= 365 ? '1Y' : '5Y';
    chart = createChart($('gChart'), {
      tick: () => tick(false),
      alarmMoved: (a) => { const x = S.alarms.find((y) => y.id === a.id); if (x) { x.value = Math.round(a.value); x.active = true; S.astate[a.id] = { armed: true }; save(); syncAll(); refreshAlarms(); toast(`Alarm ${n2(x.value, 0)} TL olarak güncellendi`); } },
    });
    try {
      const { pts, note } = await series(GOLD, rid);
      if (open !== d) return;
      const t0 = Date.parse(d.date) - 864e5;
      const pays = (d.payments || []).map((p) => ({ t: Date.parse(p.date), has: p.has }));
      const out = pts.filter((p) => p.t >= t0).map((p) => {
        let h = has0; for (const x of pays) if (x.t <= p.t) h -= x.has;
        return { t: p.t, v: Math.max(0, h) * p.v };
      });
      if (g && out.length) out.push({ t: Date.now(), v: rem * g });
      if (out.length < 2) { $('gLoad').textContent = 'Grafik için yeterli veri yok'; return; }
      $('gLoad').hidden = true;
      $('gNote').textContent = note || '';
      chart.set(out, rid === '5Y' ? '1Y' : rid);
      chartAlarms();
      chart.marks(pays.map((x) => ({ t: x.t })));
    } catch { $('gLoad').textContent = 'Grafik alınamadı'; }
    if (first && paid) stampAnim();
  }
  function chartAlarms() {
    if (!chart || !open) return;
    const own = S.alarms.filter((a) => a.pair === `debt:${open.id}` && a.type !== 'chg');
    chart.alarms([{ id: 'ref', type: 'ref', value: open.recv, active: true, label: `Aldığın ${tl(open.recv)}` }, ...own]);
  }
  function refreshAlarms() {
    const box = document.getElementById('gAlarms');
    if (!box || !open) return;
    alarmsInto(box, `debt:${open.id}`, 'Bu borç için alarm yok. Örneğin "150.000 TL altına inince" ya da "180.000 TL olunca" haber al.');
    chartAlarms();
  }
  function stampAnim() {
    const s = document.getElementById('gStamp');
    if (!s || reduced) return;
    animate(s, { transform: ['scale(2.4) rotate(-24deg)', 'scale(1) rotate(-12deg)'], opacity: [0, 1] }, { type: 'spring', stiffness: 300, damping: 14 });
    tick(true);
  }

  return { renderCards, paintCards, editor, closeDebt, isOpen: () => !!open, open: openDebt, refreshAlarms };
}
