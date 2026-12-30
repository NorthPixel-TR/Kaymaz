package app.kaymaz;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Neyin engelleneceğine karar veren saf mantık (Android'e bağımlı değil, test edilebilir). */
final class Kurallar {
    static final int YOK = 0, ORT = 1, OYNATICI = 2;

    private static final Set<String> TAMAMEN = kume(
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme",
            "com.zhiliaoapp.musically.go", "com.tiktok.lite.go", "com.ss.android.ugc.tiktok.lite",
            // Instagram Lite'ta Reels ekranı ayırt edilemediği için tamamı kapalı.
            "com.instagram.lite");
    private static final Set<String> YOUTUBE = kume(
            "com.google.android.youtube", "app.revanced.android.youtube", "app.rvx.android.youtube");
    private static final String INSTAGRAM = "com.instagram.android";
    private static final Set<String> TARAYICI = kume(
            "com.android.chrome", "com.chrome.beta", "com.sec.android.app.sbrowser", "org.mozilla.firefox",
            "org.mozilla.focus", "com.microsoft.emmx", "com.brave.browser", "com.opera.browser",
            "com.opera.mini.native", "com.opera.gx", "com.duckduckgo.mobile.android", "com.vivaldi.browser",
            "com.mi.globalbrowser", "com.yandex.browser", "com.kiwibrowser.browser");
    private static final Set<String> ADRES_CUBUGU = kume(
            "url_bar", "location_bar_edit_text", "mozac_browser_toolbar_url_view", "url_field",
            "omnibarTextInput", "url", "url_bar_title", "bro_omnibar_address_title_text", "ADDRESSBAR_URL");

    private static final Pattern YASAK_ADRES = Pattern.compile(
            "^(https?://)?([a-z0-9-]+\\.)*(tiktok\\.com|douyin\\.com)([/?#].*)?$"
            + "|^(https?://)?([a-z0-9-]+\\.)*youtube\\.com/(shorts([/?#].*)?|(hashtag|feed)/shorts.*)$"
            + "|^(https?://)?([a-z0-9-]+\\.)*instagram\\.com/([^/]+/)?reels?([/?#].*)?$"
            + "|^(https?://)?([a-z0-9-]+\\.)*facebook\\.com/reels?([/?#].*)?$");
    private static final Pattern YT_ADRES = Pattern.compile("^(https?://)?([a-z0-9-]+\\.)*youtube\\.com([/?#].*)?$");
    private static final Pattern SHORT_SONU = Pattern.compile(
            "\\b(play|watch)\\s+shorts?\\b|(\\bshorts?\\b|k[ıi]sa video).*(oynat|izle)|#shorts?\\b");

    private Kurallar() {}

    private static Set<String> kume(String... s) { return new HashSet<String>(Arrays.asList(s)); }

    static boolean tamamenYasak(String paket) { return TAMAMEN.contains(paket); }
    static boolean youtube(String paket) { return YOUTUBE.contains(paket); }
    static boolean instagram(String paket) { return INSTAGRAM.equals(paket); }
    static boolean tarayici(String paket) { return TARAYICI.contains(paket); }
    static boolean ilgili(String p) { return tamamenYasak(p) || youtube(p) || instagram(p) || tarayici(p); }

    /** Ayar, izin ve pil sayfaları: kilitliyken KAYMAZ'ın adı geçen her sayfa kapalıdır (listeler dahil). */
    private static final Set<String> AYARLAR = kume(
            "com.android.settings", "com.miui.securitycenter", "com.miui.securitymanager", "com.lbe.security.miui",
            "com.miui.powerkeeper", "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.samsung.accessibility", "com.samsung.android.lool");
    private static final Set<String> KURUCULAR = kume(
            "com.android.packageinstaller", "com.google.android.packageinstaller", "com.miui.packageinstaller");
    private static final Set<String> ANA_EKRANLAR = kume("com.miui.home", "com.mi.android.globallauncher");
    /** Erişilebilirlikteki KAYMAZ sayfasında görünen servis açıklamasının başı. */
    static final String ACIKLAMA = "tiktok, reels ve shorts videolarını engeller";
    private static final Pattern SILME = Pattern.compile("kald[ıi]r|uninstall|\\bsil(mek|insin)?\\b");

    static boolean kapi(String paket) { return AYARLAR.contains(paket) || KURUCULAR.contains(paket) || anaEkran(paket); }
    static boolean anaEkran(String paket) { return ANA_EKRANLAR.contains(paket); }

    /** Ekrandaki yazılara göre KAYMAZ buradan kapatılabilir, izni alınabilir ya da silinebilir mi? */
    static boolean kapatmaEkrani(String paket, List<String> yazilar) {
        boolean ad = false, silme = false, ayniYazida = false;
        for (String y : yazilar) {
            String s = y.trim().toLowerCase(Locale.ROOT);
            boolean adVar = s.contains("kaymaz") || s.startsWith(ACIKLAMA), silmeVar = SILME.matcher(s).find();
            ad |= adVar;
            silme |= silmeVar;
            ayniYazida |= adVar && silmeVar;
        }
        if (AYARLAR.contains(paket)) return ad;
        // Kurucuda güncelleme serbest kalmalı. Ana ekranda simgenin adı ile başka uygulamanın "kaldır"ı
        // yan yana durabilir; orada ya aynı yazıda ya da küçük bir pencerede olmalı.
        return ayniYazida || ad && silme && (!anaEkran(paket) || yazilar.size() <= 8);
    }

    private static final Set<String> MENU_YAZILARI = kume("kayan pencere", "paylaş", "uygulama bilgisi", "kaldır",
            "floating window", "share", "app info", "uninstall", "remove");

    /** Ana ekranda simgeye basılı tutunca çıkan menünün yazılarından biri mi? */
    static boolean menuYazisi(CharSequence y) {
        return y != null && MENU_YAZILARI.contains(y.toString().replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Menüde uygulamanın adı yazmaz, o yüzden yerine bakılır: menü, simgesinin hemen üstünde açılır.
     * Yan simgenin menüsü de aynı yere düşebilir; o zaman fazladan kapatmak, kaçırmaktan iyidir.
     */
    static boolean menuKaymazin(int menuSol, int menuSag, int menuAlt, int simgeSol, int simgeUst, int simgeSag, int simgeAlt,
                                int ekranEn, int ekranBoy) {
        int orta = (simgeSol + simgeSag) / 2, pay = ekranEn / 20;
        return orta >= menuSol - pay && orta <= menuSag + pay
                && simgeAlt > menuAlt && simgeUst - menuAlt < ekranBoy * 3 / 20;
    }

    static String[] izlenenler(boolean kilitli) {
        Set<String> h = new HashSet<String>(TAMAMEN);
        if (kilitli) {
            h.addAll(AYARLAR);
            h.addAll(KURUCULAR);
            h.addAll(ANA_EKRANLAR);
        }
        h.addAll(YOUTUBE);
        h.addAll(TARAYICI);
        h.add(INSTAGRAM);
        return h.toArray(new String[0]);
    }

    /** "paket:id/ad" içinden yalnızca adı verir. */
    static String kisaId(String id) {
        if (id == null) return "";
        int i = id.lastIndexOf('/');
        return i < 0 ? id : id.substring(i + 1);
    }

    static boolean adresCubugu(String id) { return ADRES_CUBUGU.contains(kisaId(id)); }

    private static String temizAdres(CharSequence a) {
        return a == null ? "" : a.toString().replaceAll("[\\u200e\\u200f\\u202a-\\u202e]", "").trim().toLowerCase(Locale.ROOT);
    }
    static boolean yasakAdres(CharSequence a) { return YASAK_ADRES.matcher(temizAdres(a)).matches(); }
    static boolean youtubeAdresi(CharSequence a) { return YT_ADRES.matcher(temizAdres(a)).matches(); }

    /** Bu ögenin kimliği tam ekran Shorts/Reels oynatıcısına mı ait? */
    static boolean oynatici(String paket, String id) {
        String k = kisaId(id);
        // Dikkat: Instagram'da "reel_viewer_*" Hikâyeler'dir, Reels'in adı "clips_viewer_*".
        if (instagram(paket)) return k.startsWith("clips_viewer");
        if (youtube(paket)) return k.startsWith("reel_recycler") || k.startsWith("reel_watch") || k.startsWith("reel_player");
        return false;
    }

    /** Tek sorguda aranabilen, bilinen oynatıcı kimlikleri (tam tarama beklenmeden yakalamak için). */
    static String[] oynaticiIdleri(String paket) {
        if (instagram(paket)) return new String[]{paket + ":id/clips_viewer_view_pager"};
        if (youtube(paket)) return new String[]{paket + ":id/reel_recycler"};
        return new String[0];
    }

    /** "Shorts" raf başlığı ya da sekmesi (kapak değil). */
    static boolean shortsBasligi(CharSequence metin) {
        if (metin == null) return false;
        String s = metin.toString().trim().toLowerCase(Locale.ROOT);
        return s.equals("shorts") || s.startsWith("shorts,");
    }

    /** YouTube'da bu metin bir Shorts kapağına, adına ya da "Shorts" sekmesine mi ait? */
    static boolean shortsMetni(CharSequence metin) {
        if (metin == null || metin.length() == 0) return false;
        String s = metin.toString().trim().toLowerCase(Locale.ROOT);
        if (shortsBasligi(s)) return true;
        // Yalnızca sonuna bak: başlığında "shorts" geçen normal videolar örtülmesin.
        return SHORT_SONU.matcher(s.length() > 45 ? s.substring(s.length() - 45) : s).find();
    }
}
