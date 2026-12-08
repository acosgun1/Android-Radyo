# Sade Radyo

Samsung Galaxy S10e (Android 9–12) için sade, büyük tuşlu Türkiye radyosu.

- Kanallar ve ★ Favoriler sekmeleri, arama kutusu
- Kanala dokun → çalar; ☆ yıldıza dokun → favorilere ekler
- Ekran kapalıyken ve uygulama kapatılınca da çalmaya devam eder (bildirim + kilit ekranı kontrolleri)
- Bağlantı koparsa kendiliğinden yeniden dener, kulaklık çıkınca durur
- Kanal listesi radio-browser.info'dan güncel olarak çekilir, cihazda saklanır
- ⚙ Ayarlar: listeyi yenile, pil kısıtlamasını kapat, hakkında

## APK'yı alma — Yol 1: GitHub (bilgisayara bir şey kurmadan)

1. github.com'da yeni bir depo (repository) aç, örn. `SadeRadyo`.
2. "uploading an existing file" bağlantısıyla bu klasörün **içindekileri** sürükle-bırak yükle
   (gizli `.github` klasörü de gitmeli; görünmüyorsa `.github/workflows/build-apk.yml`
   dosyasını "Add file → Create new file" ile aynı adla oluşturup içeriğini yapıştır).
3. **Actions** sekmesinde "APK Derle" çalışır (~5 dk). Bitince işe tıkla →
   alttaki **SadeRadyo-apk** dosyasını indir, zip'ten `app-release.apk` çıkar.

## Yol 2: Android Studio

Klasörü Android Studio ile aç → Build → Build APK(s). APK: `app/build/outputs/apk/`.

## Telefona kurma (S10e)

1. APK'yı telefona at (Drive, kablo, WhatsApp'ta kendine vb.) ve dosyaya dokun.
2. "Bilinmeyen uygulamaları yükle" izni sorulursa o kaynak için izin ver.
3. İlk açılışta ⚙ → "Arka planda kesilmesin" seçeneğini onayla.
   Ayrıca: Ayarlar → Pil ve cihaz bakımı → Pil → Arka plan kullanım sınırları →
   "Hiç uyku moduna geçmeyen uygulamalar" listesine Sade Radyo'yu ekle.
