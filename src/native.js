import { Capacitor } from '@capacitor/core';
import { LocalNotifications } from '@capacitor/local-notifications';
import { Haptics, ImpactStyle } from '@capacitor/haptics';
import { StatusBar, Style } from '@capacitor/status-bar';
import { BackgroundRunner } from '@capacitor/background-runner';
import { App } from '@capacitor/app';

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
