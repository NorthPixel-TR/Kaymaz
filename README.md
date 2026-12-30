<p align="center"><img src="logo/kaymaz-logo.png" width="160" alt="KAYMAZ logosu"></p>
<h1 align="center">KAYMAZ</h1>
<p align="center"><b>Parmak kaymaz, gün kaymaz.</b><br>TikTok, Reels ve Shorts'u engelleyen Android uygulaması.</p>

**[APK'yı indir](https://github.com/NorthPixel-TR/kaymaz/raw/main/apk/KAYMAZ.apk)** (Android 8.0 ve üstü)

> İlk sürümdür; gerçek telefonlarda henüz denenmedi. Kaçak görürsen issue aç.

## Ne yapar?

| Uygulama | Davranış |
|---|---|
| TikTok | Açılınca ekran kararır, ana ekrana döner |
| Instagram | Reels açılınca geri atar; mesajlar ve hikâyeler açık kalır |
| Instagram Lite | Tamamen kapalı |
| YouTube | Shorts açılmaz; kapakları ve adları siyahla örtülür |
| Tarayıcılar | TikTok, Reels ve Shorts adresleri engellenir |

## Kurulum

1. APK'yı indirip kur.
2. KAYMAZ'ı aç, **Erişilebilirlik ayarlarını aç** düğmesine bas ve KAYMAZ'ı etkinleştir.
3. "Kısıtlı ayar" uyarısı çıkarsa: **Uygulama bilgisi → ⋮ → Kısıtlanmış ayarlara izin ver**, sonra 2. adıma dön.
4. Pil ayarını **Kısıtlanmamış** yap. Xiaomi, Redmi ve POCO'da otomatik başlatmayı da aç.

Ayarlarda "hatalı çalışıyor" yazarsa KAYMAZ'ı erişilebilirlikte kapatıp yeniden aç. Tekrarlarsa uygulamadaki **Hata raporunu paylaş** düğmesini kullan.

## Kilit (isteğe bağlı)

Kendini durdurmak isteyenler için. Kurarsan KAYMAZ, kendisini kapatma, izinlerini alma, zorla durdurma ve silme ekranlarından seni geri atar. Ayarlarda KAYMAZ'ın adı geçen listeler de (erişilebilirlik ve uygulama listesi gibi) o sırada kapanır.

- **Ders modu (25 dakika, 1 saat, 2 saat):** Süre bitince kilit kendiliğinden kalkar.
- **Hep kilitli:** Uygulamada **Kapatma isteği ver**e bas; kapı seçtiğin beklemeden (10 dakika ya da 24 saat) sonra bir süreliğine açılır.
- **Arkadaş şifresi (isteğe bağlı):** Kapıyı hemen, 15 dakikalığına açar.

Tam kaçışsız değildir: güvenli mod veya bilgisayar bağlantısı (adb) her zaman çalışır. Yalnızca kendi cihazına kur.

## Gizlilik

KAYMAZ, ekrandaki Shorts ve Reels'i bulmak için erişilebilirlik iznini kullanır. İnternet izni yoktur; telefondan dışarı veri gönderemez. Yalnızca engelleme sayısını ve varsa son hataların teknik kaydını telefonda tutar; kaydı sen paylaşmadıkça kimse göremez.

## Bilinen sınırlar

- Çok hızlı kaydırırken kapağın kenarı bir an görünebilir; siyahlık rafın biraz dışına da taşabilir.
- Instagram ana akışına karışan videolar görünebilir; tam ekran Reels'e geçince engellenir.
- YouTube veya Instagram arayüzünü değiştirirse güncelleme gerekebilir.

## Derleme (Ubuntu 24.04)

```bash
sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange zip curl openssl
./derle.sh
```

İlk derlemede kendi imza anahtarın üretilir. `kaymaz.jks` ve `imza.sifre` dosyalarını sakla ve paylaşma.
