package app.kaymaz;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Base64;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Kullanıcının kendi isteğiyle kurduğu kilit: KAYMAZ'ı kapatan ayar ekranlarını kapatır.
 * Çıkış yolu hep vardır: ders modu süresi dolunca kendiliğinden kalkar; diğerleri bekleme isteğiyle
 * (10 dakika ya da 24 saat) veya kurulduysa arkadaş şifresiyle açılır.
 */
final class Kilit {
    static final long SAAT = 3600000L, BEKLEME = 24 * SAAT, ACIK_SURE = SAAT, SIFRE_SURESI = SAAT / 4;
    static final long KISA_BEKLEME = SAAT / 6;
    private static final int HAK = 5;

    private Kilit() {}

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("kilit", Context.MODE_PRIVATE); }

    static boolean aktif(Context c) {
        return p(c).getBoolean("aktif", false) && (!ders(c) || kalanDers(c) > 0);
    }
    /** Süresi dolunca kendiliğinden kalkan ders modu mu? */
    static boolean ders(Context c) { return p(c).contains("dersSuresi"); }
    static long kalanDers(Context c) { return Math.max(0, p(c).getLong("dersSuresi", 0) - gecen(c, "ders")); }
    static long bekleme(Context c) { return p(c).getLong("bekleme", BEKLEME); }
    private static long acikSure(Context c) { return bekleme(c) < BEKLEME ? SIFRE_SURESI : ACIK_SURE; }

    static void dersKur(Context c, long sure) {
        isaretle(c, p(c).edit().clear().putBoolean("aktif", true).putLong("dersSuresi", sure), "ders").commit();
    }

    static void sifresizKur(Context c, long bekleme) {
        p(c).edit().clear().putBoolean("aktif", true).putLong("bekleme", bekleme).commit();
    }
    static boolean sifreVar(Context c) { return p(c).contains("ozet"); }
    static boolean istekVar(Context c) { return p(c).contains("istek"); }

    /** Kilit kurulu ve kapı şu an kapalı mı? */
    static boolean kapali(Context c) { return aktif(c) && kalanAcik(c) <= 0; }

    static void kur(Context c, String sifre) throws GeneralSecurityException {
        SharedPreferences.Editor e = p(c).edit().clear().putBoolean("aktif", true);
        if (!sifre.isEmpty()) {
            byte[] tuz = new byte[16];
            new SecureRandom().nextBytes(tuz);
            e.putString("tuz", yaz(tuz)).putString("ozet", yaz(ozet(sifre, tuz)));
        }
        e.commit();
    }

    /** Yalnızca kapı açıkken kaldırılabilir. */
    static boolean kaldir(Context c) { return !kapali(c) && p(c).edit().clear().commit(); }

    static void iste(Context c) {
        if (istekVar(c)) return;
        isaretle(c, p(c).edit(), "istek").apply();
    }

    /** İsteği ve açık kapıyı geri alır. */
    static void hemenKilitle(Context c) {
        p(c).edit().remove("istek").remove("istekSayac").remove("istekAcilis")
                .remove("sifreAn").remove("sifreAcilis").apply();
    }

    /** null: doğru. Aksi hâlde kullanıcıya gösterilecek neden. */
    static String sifreyleAc(Context c, String sifre) throws GeneralSecurityException {
        long simdi = System.currentTimeMillis(), ceza = p(c).getLong("ceza", 0) - simdi;
        if (ceza > 0 && ceza <= SIFRE_SURESI) return "Çok fazla deneme. " + dakika(ceza) + " dakika sonra dene.";
        byte[] beklenen = Base64.decode(p(c).getString("ozet", ""), Base64.NO_WRAP);
        byte[] tuz = Base64.decode(p(c).getString("tuz", ""), Base64.NO_WRAP);
        if (sifre.isEmpty() || !MessageDigest.isEqual(beklenen, ozet(sifre, tuz))) {
            int yanlis = p(c).getInt("yanlis", 0) + 1;
            SharedPreferences.Editor e = p(c).edit().putInt("yanlis", yanlis % HAK);
            if (yanlis >= HAK) e.putLong("ceza", simdi + SIFRE_SURESI);
            e.commit();
            return "Şifre yanlış.";
        }
        p(c).edit().putInt("yanlis", 0).putLong("sifreAn", SystemClock.elapsedRealtime())
                .putInt("sifreAcilis", acilis(c)).commit();
        return null;
    }

    /** Kapının açık kalacağı süre (ms); kapalıysa 0. */
    static long kalanAcik(Context c) {
        SharedPreferences p = p(c);
        long sifreden = 0;
        if (p.contains("sifreAn") && p.getInt("sifreAcilis", -1) == acilis(c)) {
            sifreden = SIFRE_SURESI - (SystemClock.elapsedRealtime() - p.getLong("sifreAn", 0));
        }
        long gecen = gecen(c, "istek"), bekleme = bekleme(c);
        long istekten = istekVar(c) && gecen >= bekleme ? bekleme + acikSure(c) - gecen : 0;
        return Math.max(0, Math.max(sifreden, istekten));
    }

    static long kalanBekleme(Context c) { return Math.max(0, bekleme(c) - gecen(c, "istek")); }

    /** Açılma süresi kullanılmadan geçen istek artık geçersizdir. */
    static void eskiyiTemizle(Context c) {
        if (istekVar(c) && gecen(c, "istek") >= bekleme(c) + acikSure(c)) {
            p(c).edit().remove("istek").remove("istekSayac").remove("istekAcilis").apply();
        }
    }

    private static SharedPreferences.Editor isaretle(Context c, SharedPreferences.Editor e, String ad) {
        return e.putLong(ad, System.currentTimeMillis())
                .putLong(ad + "Sayac", SystemClock.elapsedRealtime()).putInt(ad + "Acilis", acilis(c));
    }

    private static long gecen(Context c, String ad) {
        SharedPreferences p = p(c);
        if (!p.contains(ad)) return 0;
        return gecenSure(System.currentTimeMillis() - p.getLong(ad, 0),
                SystemClock.elapsedRealtime() - p.getLong(ad + "Sayac", 0), p.getInt(ad + "Acilis", -1) == acilis(c));
    }

    /** Cihaz yeniden başlamadıysa saat ayarıyla oynamak işe yaramasın: gerçek geçen süre sayılır. */
    static long gecenSure(long duvar, long sayac, boolean ayniAcilis) { return Math.max(0, ayniAcilis ? sayac : duvar); }

    static long dakika(long ms) { return (ms + 59999) / 60000; }

    private static int acilis(Context c) { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0); }
    private static String yaz(byte[] b) { return Base64.encodeToString(b, Base64.NO_WRAP); }
    private static byte[] ozet(String s, byte[] tuz) throws GeneralSecurityException {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(s.toCharArray(), tuz, 60000, 256)).getEncoded();
    }
}
