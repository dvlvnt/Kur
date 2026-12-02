# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
Tek kullanıcı: Levent. Belçika'da çalışan, Polonya ile Türkiye arasında para taşıyan Türkçe konuşan biri. Kişisel uygulama, Play Store yok.
Üç kullanım anı (kullanıcı onayladı):
- Sabah işe gitmeden kısa bakış: kurlar ve kalan borç, birkaç saniyede.
- Kuyumcuda ya da borç öderken: gram altın fiyatı, kuyumcu farkı, kalan borcun bugünkü TL karşılığı, ödeme kaydı.
- Akşam detaylı inceleme: grafikler, geçmiş, karşılaştırma.

## Product Purpose
EUR, PLN, TRY, USD, altın ve kripto kurlarını izlemek, alarm kurmak ve altın ya da döviz cinsinden alınmış borçları takip etmek. Başarı: tek bakışta "bugün durum ne" sorusunun cevabı ve borcun alındığı günden bugüne doğru hesap.

## Positioning
Kur takibi ile altın borcu takibini aynı yerde yapar: borç alındığı birimde (gr 22 ayar, çeyrek, EUR) tutulur, ödemeler farklı birimlerde girilebilir, hesap saf altın üzerinden yapılır, bugünkü değer kuyumcu farkıyla gösterilir.

## Operating Context
- Telefon (Android), tek elle, çoğu zaman dışarıda ya da işe giderken.
- Kurlar ve borçlar eşit önemde.
- Veri kaynakları: Twelve Data (anahtarlı, dakikalık), Frankfurter (günlük), Binance (altın, kripto).
- WhatsApp ile borç durumu paylaşılır (resim, PDF, yazı).

## Capabilities and Constraints
- Jetpack Compose + Material 3, Kotlin. minSdk 26.
- Arayüz yalnızca Türkçe. Para birimi biçimi tr-TR (1.234,56).
- Figtree fontu ₺ ve ≈ içermiyor: "TL" yazılır.
- Özellikler: izleme listesi, kur sayfası (grafik, alarm çizgileri, performans, bozdurma puanı, not), çevirici (masraf, çoklu para), borçlar (altın ve döviz, ödemeler, ödeme planı, kuyumcu farkı, borcun ilk günü, paylaşma), alarmlar (tam ekran dahil), birikim, gönderimler, maaş, karşılaştırma, kuyumcu fiyatları, widget'lar, sabah özeti, haftalık rapor, zirve uyarısı, parmak izi kilidi, gizli mod, şifreli veri ve yedek.
- Temalar: TradingView (varsayılan), Spotify, Gece (otomatik geçiş saatli).

## Brand Commitments
- Kullanıcı görünümün TradingView gibi olmasını istedi (bağlayıcı). Spotify ve Gece temaları seçenek olarak kalır.
- Önceki denemeler "çirkin" bulundu; yapay zeka uygulaması gibi görünmemeli.
- Uygulama adı: Kur N. İkon: mum grafik.

## Evidence on Hand
Gerçek kullanıcı verisi telefonda; tasarımda örnek borç: 31,25 gr 22 ayar, 17 Ağustos 2026, gönderilen 200.000 TL.

## Product Principles
- Önce bugün: açılınca ilk görülen şey güncel durum.
- Borç alındığı birimde konuşur; hesap saf altınla yapılır ama kullanıcıya iç birim gösterilmez.
- Para hassas: gizli mod, kilit, şifreli veri her zaman yerinde.
- Her rakamın kaynağı ve zamanı belli olmalı.
