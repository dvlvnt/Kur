import { Capacitor } from '@capacitor/core';
import { LocalNotifications } from '@capacitor/local-notifications';
import { Haptics, ImpactStyle } from '@capacitor/haptics';
import { StatusBar, Style } from '@capacitor/status-bar';
import { BackgroundRunner } from '@capacitor/background-runner';
import { App } from '@capacitor/app';
import { Filesystem, Directory, Encoding } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';
import { BiometricAuth } from '@aparajita/capacitor-biometric-auth';

export const NATIVE = Capacitor.isNativePlatform();
const LABEL = 'com.dvlvnt.kur.check';

let lastTick = 0;
export function tick(strong) {
  const now = performance.now();
  if (!strong && now - lastTick < 30) return;
  lastTick = now;
  if (NATIVE) Haptics.impact({ style: strong ? ImpactStyle.Medium : ImpactStyle.Light }).catch(() => {});
  else try { navigator.vibrate && navigator.vibrate(strong ? 10 : 3); } catch { /* yok */ }
}

export function statusBarColor(c) {
  if (!NATIVE) return;
  StatusBar.setBackgroundColor({ color: c }).catch(() => {});
}
export function statusBar() {
  if (!NATIVE) return;
  StatusBar.setBackgroundColor({ color: '#0F1012' }).catch(() => {});
  StatusBar.setStyle({ style: Style.Dark }).catch(() => {});
}

let chan = false;
async function channel() {
  if (!NATIVE || chan) return;
  chan = true;
  try {
    await LocalNotifications.createChannel({ id: 'kur-ozet', name: 'Sabah özeti', description: 'Her sabah günün kurları', importance: 3, visibility: 1 });
    await LocalNotifications.createChannel({ id: 'kur-alarm', name: 'Kur alarmları', description: 'Belirlediğin kura ulaşınca', importance: 5, visibility: 1, vibration: true, lights: true, lightColor: '#D3AE5B' });
  } catch { /* yok */ }
}

export async function askPermission() {
  if (!NATIVE) return true;
  await channel();
  try {
    let p = await LocalNotifications.checkPermissions();
    if (p.display !== 'granted') p = await LocalNotifications.requestPermissions();
    return p.display === 'granted';
  } catch { return false; }
}

let nid = 1000;
export async function notify(title, body, pair) {
  if (!NATIVE) return;
  await channel();
  try {
    await LocalNotifications.schedule({ notifications: [{ id: nid++, title, body, channelId: 'kur-alarm', smallIcon: 'ic_stat_kur', iconColor: '#D3AE5B', extra: { pair } }] });
  } catch { /* yok */ }
}

export function onNotificationTap(fn) {
  if (!NATIVE) return;
  LocalNotifications.addListener('localNotificationActionPerformed', (a) => {
    const p = a.notification && a.notification.extra && a.notification.extra.pair;
    if (p) fn(p);
  }).catch(() => {});
}

// arka plan çalıştırıcısına ayarları gönder
export async function syncRunner(cfg, state, extra = {}) {
  if (!NATIVE) return;
  await channel();
  try { await BackgroundRunner.dispatchEvent({ label: LABEL, event: 'sync', details: { cfg, state, ...extra } }); } catch (e) { console.warn('runner sync', e); }
}
export async function pullRunner() {
  if (!NATIVE) return null;
  try { return await BackgroundRunner.dispatchEvent({ label: LABEL, event: 'pull', details: {} }); } catch { return null; }
}

// Android geri tuşu: önce pencereleri ve sayfaları kapatır, en son uygulamadan çıkar
export function onBackButton(handler) {
  if (!NATIVE) return;
  App.addListener('backButton', () => { if (!handler()) App.exitApp(); }).catch(() => {});
}

// Yedek dosyası: telefonda Belgeler/Kur klasörüne yazar, ardından paylaşma menüsünü açar
// (Drive, WhatsApp, e-posta...). Tarayıcıda dosya olarak indirir.
export async function saveBackup(name, text) {
  if (!NATIVE) {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([text], { type: 'application/json' }));
    a.download = name; a.click(); setTimeout(() => URL.revokeObjectURL(a.href), 4000);
    return { saved: true, shared: false };
  }
  let saved = false;
  try {
    await Filesystem.writeFile({ path: `Kur/${name}`, data: text, directory: Directory.Documents, encoding: Encoding.UTF8, recursive: true });
    saved = true;
  } catch { /* bazı telefonlarda Belgeler'e yazılamaz, paylaşma yeter */ }
  let shared = false;
  try {
    const r = await Filesystem.writeFile({ path: name, data: text, directory: Directory.Cache, encoding: Encoding.UTF8 });
    await Share.share({ title: 'Kur yedeği', files: [r.uri], dialogTitle: 'Yedeği nereye kaydedeyim?' });
    shared = true;
  } catch { /* paylaşma iptal edildi */ }
  return { saved, shared };
}

// Her açılışta sessiz otomatik yedek: Belgeler/Kur/kur-otomatik-yedek.json
export async function autoBackup(text) {
  if (!NATIVE) return;
  try { await Filesystem.writeFile({ path: 'Kur/kur-otomatik-yedek.json', data: text, directory: Directory.Documents, encoding: Encoding.UTF8, recursive: true }); } catch { /* yok */ }
}

/* ---------- parmak izi kilidi ---------- */
export async function bioAvailable() {
  if (!NATIVE) return true;
  try { const r = await BiometricAuth.checkBiometry(); return !!(r.isAvailable || r.deviceIsSecure); } catch { return false; }
}
export async function bioAuth() {
  if (!NATIVE) return true;
  try {
    await BiometricAuth.authenticate({ reason: 'Kur', androidTitle: 'Kur kilitli', androidSubtitle: 'Parmak izinle ya da ekran kilidinle aç', allowDeviceCredential: true, cancelTitle: 'Vazgeç' });
    return true;
  } catch { return false; }
}
// uygulama arka plana gidip geri gelince
export function onAppState(fn) {
  if (!NATIVE) return;
  App.addListener('appStateChange', (s) => fn(!!s.isActive)).catch(() => {});
}

/* ---------- altın borcu ödeme hatırlatıcıları (her ay, belirlenen günde 10:00) ---------- */
export async function schedulePlans(list, oldIds) {
  if (!NATIVE) return [];
  await channel();
  try { if (oldIds && oldIds.length) await LocalNotifications.cancel({ notifications: oldIds.map((id) => ({ id })) }); } catch { /* yok */ }
  if (!list.length) return [];
  const notifications = list.map((x, i) => ({
    id: 5000 + i, title: 'Altın borcu ödeme günü', body: x.body, channelId: 'kur-alarm', smallIcon: 'ic_stat_kur', iconColor: '#F59E0B',
    schedule: { on: { day: x.day, hour: 10, minute: 0 }, allowWhileIdle: true }, extra: { pair: x.pair },
  }));
  try { await LocalNotifications.schedule({ notifications }); } catch { return []; }
  return notifications.map((n) => n.id);
}
