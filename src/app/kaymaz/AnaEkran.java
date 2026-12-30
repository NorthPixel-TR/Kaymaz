package app.kaymaz;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.security.GeneralSecurityException;

/** Durum ve kurulum ekranı. Bilerek "kapat" düğmesi yok. */
public class AnaEkran extends Activity {
    private static final int LIME = 0xFFC6FF3D, KIRMIZI = 0xFFFF3B5C, GRI = 0xFFB4B4BE, KART = 0xFF18181F;
    private TextView durum, sayac;
    private LinearLayout kurulum, kilit;
    private long denemeAn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Rapor.kur(this);
        LinearLayout k = new LinearLayout(this);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setPadding(dp(24), dp(24), dp(24), dp(32));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(180), dp(180));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        k.addView(logo, lp);
        yazi(k, "KAYMAZ", 34, Color.WHITE, true).setGravity(Gravity.CENTER);
        yazi(k, "Parmak kaymaz, gün kaymaz.", 16, GRI, false).setGravity(Gravity.CENTER);

        durum = yazi(k, "", 20, LIME, true);
        durum.setGravity(Gravity.CENTER);
        durum.setPadding(0, dp(28), 0, dp(8));
        sayac = yazi(k, "", 16, Color.WHITE, false);
        sayac.setGravity(Gravity.CENTER);

        kurulum = kart(k);
        yazi(kurulum, "Bekçiyi göreve çağır", 18, Color.WHITE, true);
        yazi(kurulum, "1. Erişilebilirlik ayarlarını aç.\n2. İndirilen uygulamalar (Yüklü uygulamalar) bölümünde KAYMAZ'a gir ve aç.", 16, GRI, false);
        dugme(kurulum, "Erişilebilirlik ayarlarını aç", new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        yazi(kurulum, "\"Kısıtlı ayar\" uyarısı mı çıktı? Uygulama bilgisini aç, sağ üstteki ⋮ menüsünden \"Kısıtlanmış ayarlara izin ver\"i seç, sonra 1. adıma dön.", 16, GRI, false);
        dugme(kurulum, "Uygulama bilgisini aç", bilgi());

        kilit = kart(k);

        LinearLayout n = kart(k);
        yazi(n, "Neler kapalı?", 18, Color.WHITE, true);
        yazi(n, "• TikTok: hiç açılmaz\n• Instagram: Reels açılınca geri atar\n• YouTube: Shorts açılmaz, kapakları ve adları siyah\n• Tarayıcı: bunların web siteleri de kapalı", 16, GRI, false);

        LinearLayout p = kart(k);
        yazi(p, "Bekçi uyuyakalmasın", 18, Color.WHITE, true);
        yazi(p, "Bazı cihazlar arka plandaki uygulamaları öldürür ve ayarlarda \"hatalı çalışıyor\" yazar. Uygulama bilgisi › Pil bölümünden \"Kısıtlanmamış\"ı (Xiaomi'de \"Kısıtlama yok\") seç.", 16, GRI, false);
        dugme(p, "Pil ayarı için uygulama bilgisi", bilgi());
        Intent oto = new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        if ("xiaomi".equalsIgnoreCase(Build.MANUFACTURER)) {
            yazi(p, "Xiaomi, Redmi ve POCO'da KAYMAZ için otomatik başlatmayı da aç.", 16, GRI, false);
            dugme(p, "Otomatik başlatmayı aç", oto);
        }

        LinearLayout h = kart(k);
        yazi(h, "Yine mi durdu?", 18, Color.WHITE, true);
        yazi(h, "Rapor cihaz modelini ve hatanın yerini içerir, ne izlediğini içermez. Sen paylaşmadıkça telefondan çıkmaz.", 16, GRI, false);
        dugme(h, "Hata raporunu paylaş", (Intent) null);

        ScrollView s = new ScrollView(this);
        s.setFitsSystemWindows(true);
        s.addView(k);
        setContentView(s);
    }

    @Override protected void onResume() {
        super.onResume();
        goster();
        // Servis, süreçle birlikte biraz geç bağlanabilir; "takıldı" demeden önce bir daha bak.
        durum.postDelayed(new Runnable() {
            @Override public void run() { goster(); }
        }, 1500);
    }

    private void goster() {
        boolean a = acik();
        boolean c = Bekci.calisiyor;
        durum.setText(a && c ? "Bekçi görevde" : a ? "Bekçi takıldı: erişilebilirlikte KAYMAZ'ı kapatıp yeniden aç"
                : "Bekçi uyuyor, henüz koruma yok");
        durum.setTextColor(a && c ? LIME : KIRMIZI);
        kurulum.setVisibility(a && c ? View.GONE : View.VISIBLE);
        sayac.setText("Bugün " + Sayac.bugun(this) + " kez engellendi, toplam " + Sayac.toplam(this));
        kilidiGoster();
    }

    private void kilidiGoster() {
        final LinearLayout l = kilit;
        l.removeAllViews();
        Kilit.eskiyiTemizle(this);
        long acik = Kilit.kalanAcik(this);
        if (!Kilit.aktif(this)) {
            yazi(l, "Kilit", 18, Color.WHITE, true);
            yazi(l, "Zayıf anında KAYMAZ'ı kapatma, izinlerini alma ve silme ekranlarından seni geri atar. Ayarlarda KAYMAZ'ın adı geçen listeler de kapanır. Şifre gerekmez: ders modu süresi bitince kendiliğinden açılır.\n\nÖnce pil ve otomatik başlatma ayarlarını bitir; kilitliyken o sayfaya da giremezsin.", 16, GRI, false);
            dugme(l, "Kilidi kur", new Runnable() { @Override public void run() { kilitKur(); } });
        } else if (acik > 0) {
            yazi(l, "Kapı açık: " + Kilit.dakika(acik) + " dakika", 18, KIRMIZI, true);
            yazi(l, "Süre bitince kendiliğinden yine kilitlenir.", 16, GRI, false);
            dugme(l, "Hemen kilitle", new Runnable() { @Override public void run() { Kilit.hemenKilitle(AnaEkran.this); goster(); } });
            dugme(l, "Kilidi tamamen kaldır", new Runnable() { @Override public void run() {
                Kilit.kaldir(AnaEkran.this);
                Bekci.kilitDegisti();
                goster();
            } });
        } else {
            if (Bekci.calisiyor) {
                yazi(l, "Kilitli", 18, LIME, true);
            } else {
                yazi(l, "Kilit kurulu ama bekçi çalışmıyor", 18, KIRMIZI, true);
                yazi(l, "Bekçi çalışmadan kilit seni durduramaz. Erişilebilirlikte KAYMAZ'ı kapatıp yeniden aç.", 16, GRI, false);
            }
            if (denemeAn > 0 && Bekci.calisiyor) {
                boolean tuttu = Bekci.sonKapi >= denemeAn;
                yazi(l, tuttu ? "Deneme: kilit çalıştı." : "Deneme: kilit seni geri atmadı. Aşağıdan hata raporunu paylaş.", 16, tuttu ? LIME : KIRMIZI, true);
            }
            dugme(l, "Kilidi dene", new Runnable() { @Override public void run() {
                denemeAn = SystemClock.elapsedRealtime();
                startActivity(bilgi());
            } });
            if (Kilit.ders(this)) {
                yazi(l, "Ders modu: " + sure(Kilit.dakika(Kilit.kalanDers(this))) + " kaldı. Sonra kilit kendiliğinden kalkar.", 16, GRI, false);
            } else if (Kilit.istekVar(this)) {
                yazi(l, "Kapı " + sure(Kilit.dakika(Kilit.kalanBekleme(this))) + " sonra bir süreliğine açılacak. O zamana kadar fikrin değişirse vazgeç.", 16, GRI, false);
                dugme(l, "Vazgeçtim, kilitli kalsın", new Runnable() { @Override public void run() { Kilit.hemenKilitle(AnaEkran.this); goster(); } });
            } else {
                yazi(l, "Kapatmak istersen istek ver; kapı " + sure(Kilit.dakika(Kilit.bekleme(this))) + " sonra açılır.", 16, GRI, false);
                dugme(l, "Kapatma isteği ver", new Runnable() { @Override public void run() { Kilit.iste(AnaEkran.this); goster(); } });
            }
            if (Kilit.sifreVar(this)) dugme(l, "Arkadaş şifresiyle aç", new Runnable() { @Override public void run() { sifreSor(); } });
        }
    }

    private EditText sifreAlani(LinearLayout ana, String ipucu) {
        EditText e = new EditText(this);
        e.setHint(ipucu);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ana.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    private LinearLayout pencereIci() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(24), dp(8), dp(24), 0);
        return l;
    }

    private void bildir(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private static String sure(long dk) {
        if (dk < 60) return dk + " dakika";
        return dk / 60 + " saat" + (dk % 60 == 0 ? "" : " " + dk % 60 + " dakika");
    }

    private void kilitKur() {
        if (!Bekci.calisiyor) {
            bildir("Önce bekçiyi göreve çağır.");
            return;
        }
        final long[] ders = {Kilit.SAAT * 25 / 60, Kilit.SAAT, 2 * Kilit.SAAT};
        new AlertDialog.Builder(this).setTitle("Hangi kilit?").setNegativeButton("Vazgeç", null)
                .setItems(new String[]{"Ders modu: 25 dakika", "Ders modu: 1 saat", "Ders modu: 2 saat",
                        "Hep kilitli, açmak için 10 dakika bekle", "Hep kilitli, açmak için 24 saat bekle",
                        "Hep kilitli, 24 saat ya da arkadaş şifresi"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        if (i < 3) onayla(ders[i], 0);
                        else if (i < 5) onayla(0, i == 3 ? Kilit.KISA_BEKLEME : Kilit.BEKLEME);
                        else sifreliKur();
                    }
                }).show();
    }

    private void onayla(final long ders, final long bekleme) {
        String s = sure(Kilit.dakika(ders > 0 ? ders : bekleme));
        new AlertDialog.Builder(this).setTitle("Kilitleyeyim mi?")
                .setMessage(ders > 0 ? "KAYMAZ " + s + " boyunca kapatılamaz, erken açma düğmesi yok. Süre bitince kilit kendiliğinden kalkar."
                        : "KAYMAZ'ı kapatmak için istek verip " + s + " beklemen gerekecek.")
                .setNegativeButton("Vazgeç", null).setPositiveButton("Kilitle", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (ders > 0) Kilit.dersKur(AnaEkran.this, ders);
                        else Kilit.sifresizKur(AnaEkran.this, bekleme);
                        Bekci.kilitDegisti();
                        goster();
                    }
                }).show();
    }

    private void sifreliKur() {
        LinearLayout l = pencereIci();
        yazi(l, "Telefonu arkadaşına ver, şifreyi o yazsın. Boş bırakırsan kapı yalnızca 24 saat bekleyerek açılır.", 16, GRI, false);
        final EditText bir = sifreAlani(l, "Arkadaş şifresi (en az 6 karakter)"), iki = sifreAlani(l, "Şifre tekrar");
        new AlertDialog.Builder(this).setTitle("Kilidi kur").setView(l).setNegativeButton("Vazgeç", null)
                .setPositiveButton("Kilitle", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String s = bir.getText().toString();
                        if (!s.equals(iki.getText().toString())) bildir("Şifreler aynı değil, kilit kurulmadı.");
                        else if (!s.isEmpty() && s.length() < 6) bildir("Şifre en az 6 karakter olmalı, kilit kurulmadı.");
                        else try {
                            Kilit.kur(AnaEkran.this, s);
                            Bekci.kilitDegisti();
                            goster();
                        } catch (GeneralSecurityException e) {
                            Rapor.atlatildi(AnaEkran.this, "kilit kur", e);
                            bildir("Kilit kurulamadı.");
                        }
                    }
                }).show();
    }

    private void sifreSor() {
        LinearLayout l = pencereIci();
        final EditText e = sifreAlani(l, "Arkadaş şifresi");
        new AlertDialog.Builder(this).setTitle("Kapıyı 15 dakika aç").setView(l).setNegativeButton("Vazgeç", null)
                .setPositiveButton("Aç", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            String hata = Kilit.sifreyleAc(AnaEkran.this, e.getText().toString());
                            if (hata != null) bildir(hata);
                            goster();
                        } catch (GeneralSecurityException x) {
                            Rapor.atlatildi(AnaEkran.this, "sifre", x);
                            bildir("Şifre denetlenemedi.");
                        }
                    }
                }).show();
    }

    private boolean acik() {
        String liste = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (liste == null) return false;
        ComponentName ben = new ComponentName(this, Bekci.class);
        for (String s : liste.split(":")) if (ben.equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }

    private Intent bilgi() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
    }

    private int dp(int d) { return Math.round(d * getResources().getDisplayMetrics().density); }

    private LinearLayout kart(LinearLayout ana) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(16), dp(20), dp(20));
        l.setBackground(zemin(KART, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(20);
        ana.addView(l, lp);
        return l;
    }

    private GradientDrawable zemin(int renk, int kose) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(renk);
        g.setCornerRadius(dp(kose));
        return g;
    }

    private TextView yazi(LinearLayout ana, String s, int boy, int renk, boolean kalin) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(boy);
        t.setTextColor(renk);
        t.setLineSpacing(0, 1.2f);
        t.setPadding(0, dp(4), 0, dp(4));
        if (kalin) t.setTypeface(Typeface.DEFAULT_BOLD);
        ana.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private void dugme(LinearLayout ana, String s, final Intent i) {
        dugme(ana, s, new Runnable() {
            @Override public void run() {
                try {
                    startActivity(i != null ? i : Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, Rapor.metin(AnaEkran.this)), "Hata raporu"));
                } catch (ActivityNotFoundException | SecurityException e) {
                    // Üretici bu ayar ekranını kaldırmış ya da kilitlemiş olabilir.
                    startActivity(bilgi());
                }
            }
        });
    }

    private void dugme(LinearLayout ana, String s, final Runnable is) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(0xFF0B0B0F);
        b.setBackground(zemin(LIME, 14));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { is.run(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(8);
        ana.addView(b, lp);
    }
}
