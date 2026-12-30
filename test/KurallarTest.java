package app.kaymaz;
public class KurallarTest {
    static int n;
    static void d(boolean b, String s) { n++; if (!b) throw new AssertionError(s); }
    static boolean ekran(String p, String... y) { return Kurallar.kapatmaEkrani(p, java.util.Arrays.asList(y)); }
    public static void main(String[] a) {
        String yt = "com.google.android.youtube", ig = "com.instagram.android";
        d(Kurallar.tamamenYasak("com.zhiliaoapp.musically"), "tiktok");
        d(!Kurallar.ilgili("com.whatsapp"), "whatsapp");
        d(Kurallar.oynatici(yt, yt + ":id/reel_recycler"), "yt oynatici");
        d(!Kurallar.oynatici(yt, yt + ":id/watch_player"), "yt normal video");
        d(!Kurallar.oynatici(yt, null), "null id");
        d(Kurallar.oynatici(ig, ig + ":id/clips_viewer_view_pager"), "reels");
        d(!Kurallar.oynatici(ig, ig + ":id/reel_viewer_root"), "hikaye serbest");
        d(!Kurallar.oynatici(ig, ig + ":id/clips_tab"), "sekme dugmesi tek basina");
        for (String s : new String[]{"Shorts", "Komik kedi, 1,2 Mn görüntüleme - Shorts videosunu oynat", "Funny cat, 1.2 million views - play Short", "Kısa videoyu oynat", "kedi #shorts"}) d(Kurallar.shortsMetni(s), s);
        for (String s : new String[]{null, "", "How to edit Shorts fast - 12 minutes - Go to channel - Ali - 5K views - 2 days ago - play video", "Yaz için shortcut listesi", "short film", "Ana Sayfa"}) d(!Kurallar.shortsMetni(s), "" + s);
        for (String s : new String[]{"m.youtube.com/shorts/abc", "https://www.youtube.com/shorts", "tiktok.com", "https://vm.tiktok.com/x", "www.instagram.com/reels/abc/", "instagram.com/reel/x", "instagram.com/ali/reel/x", "m.facebook.com/reel/1"}) d(Kurallar.yasakAdres(s), s);
        for (String s : new String[]{null, "", "youtube.com/watch?v=1", "instagram.com/ali", "nottiktok.com", "google.com/search?q=tiktok.com", "tiktok nedir"}) d(!Kurallar.yasakAdres(s), "" + s);
        d(Kurallar.youtubeAdresi("m.youtube.com"), "yt web"); d(!Kurallar.youtubeAdresi("youtube.com.tr.evil.com"), "sahte");
        String ay = "com.android.settings", ev = "com.miui.home";
        d(ekran(ay, "KAYMAZ", "TikTok, Reels ve Shorts videolarını engeller; YouTube'daki"), "servis sayfasi");
        d(ekran(ay, "KAYMAZ kapatılsın mı?", "Tamam"), "kapatma penceresi");
        d(ekran("com.miui.securitycenter", "KAYMAZ", "Durmaya zorla", "Kaldır"), "uygulama bilgisi");
        d(ekran("com.google.android.packageinstaller", "KAYMAZ", "Bu uygulamanın yüklemesini kaldırmak istiyor musunuz?"), "silme");
        d(!ekran("com.google.android.packageinstaller", "KAYMAZ", "Bu uygulamayı güncellemek istiyor musunuz?"), "guncelleme serbest");
        d(ekran(ay, "Erişilebilirlik", "KAYMAZ", "Açık", "TalkBack"), "servis listesi");
        d(ekran("com.miui.securitycenter", "KAYMAZ", "Diğer izinler"), "xiaomi izin sayfasi");
        d(ekran("com.google.android.permissioncontroller", "KAYMAZ izinleri"), "android izin sayfasi");
        d(!ekran(ay, "Wi-Fi", "Bluetooth", "Ekran"), "siradan ayarlar serbest");
        d(ekran(ev, "KAYMAZ", "Kaldır", "İptal"), "ana ekrandaki kucuk silme penceresi");
        d(!ekran(ay, "WhatsApp", "Durmaya zorla", "Kaldır"), "baska uygulama serbest");
        d(ekran(ev, "KAYMAZ uygulamasını kaldır"), "ana ekrandan silme");
        d(!ekran(ev, "KAYMAZ", "Oyun", "Kaldır", "Satranç", "Chrome", "Dosyalar", "Notlar", "Kamera", "Ayarlar"), "ana ekranda baska simge serbest");
        d(Kurallar.menuYazisi("Uygulama\nbilgisi") && Kurallar.menuYazisi("Kaldır") && !Kurallar.menuYazisi("Satranç"), "menu yazilari");
        // Ölçüler kullanıcının Xiaomi ekran görüntüsünden (1200x2000)
        d(Kurallar.menuKaymazin(183, 603, 220, 173, 249, 267, 380, 1200, 2000), "KAYMAZ menusu");
        d(!Kurallar.menuKaymazin(183, 603, 458, 173, 249, 267, 380, 1200, 2000), "alt siradaki SharkApp menusu serbest");
        d(!Kurallar.menuKaymazin(690, 1110, 220, 173, 249, 267, 380, 1200, 2000), "sagdaki MCPEDL menusu serbest");
        d(Kilit.gecenSure(99 * Kilit.SAAT, Kilit.SAAT, true) == Kilit.SAAT, "saati ileri almak ise yaramaz");
        d(Kilit.gecenSure(-5, 0, false) == 0, "saati geri almak eksiye dusmez");
        System.out.println(n + " kontrol gecti");
    }
}
