package app.kaymaz;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Date;

/** Kara kutu: son hatayı yalnızca telefonda saklar; kullanıcı isterse kendisi paylaşır. */
final class Rapor {
    private static boolean kurulu;

    private Rapor() {}

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("rapor", Context.MODE_PRIVATE); }

    static synchronized void kur(Context c) {
        if (kurulu) return;
        kurulu = true;
        final Context u = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler onceki = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                try {
                    yaz(u, "ÇÖKME (" + t.getName() + ")", e);
                } catch (Throwable yazilamadi) {
                    Log.w("KAYMAZ", "rapor yazilamadi", yazilamadi);
                }
                if (onceki != null) onceki.uncaughtException(t, e);
            }
        });
    }

    /** Çökmeye yol açmadan atlatılan hata. */
    static void atlatildi(Context c, String nerede, Throwable e) {
        Log.w("KAYMAZ", nerede, e);
        String imza = nerede + e.getClass().getName();
        if (imza.equals(p(c).getString("imza", ""))) return; // Aynı hatayı saniyede defalarca yazma.
        p(c).edit().putString("imza", imza).apply();
        yaz(c, "Atlatılan (" + nerede + ")", e);
    }

    private static void yaz(Context c, String baslik, Throwable e) {
        StringWriter s = new StringWriter();
        e.printStackTrace(new PrintWriter(s));
        String iz = s.toString();
        String yeni = new Date() + " " + baslik + "\n" + iz.substring(0, Math.min(3000, iz.length()));
        String eski = p(c).getString("hatalar", "");
        // Süreç ölmek üzere olabilir: apply değil commit.
        p(c).edit().putString("hatalar", (yeni + "\n" + eski).substring(0, Math.min(9000, yeni.length() + 1 + eski.length()))).commit();
    }

    static String metin(Context c) {
        StringBuilder s = new StringBuilder("KAYMAZ ").append(surum(c)).append("\n")
                .append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ").append(Build.VERSION.RELEASE).append("\n");
        s.append("Bekçi: ").append(Bekci.calisiyor ? "çalışıyor" : "çalışmıyor").append(", kilit: ")
                .append(!Kilit.aktif(c) ? "kurulu değil" : Kilit.kapali(c) ? "kapalı" : "kapı açık")
                .append(", son geri atma: ").append(Bekci.sonKapi == 0 ? "yok" : "var").append("\n");
        if (Build.VERSION.SDK_INT >= 30) {
            s.append("\nSon durmalar:\n");
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            for (ApplicationExitInfo b : am.getHistoricalProcessExitReasons(null, 0, 8)) {
                s.append(new Date(b.getTimestamp())).append(" neden=").append(b.getReason())
                        .append(" durum=").append(b.getStatus()).append(' ').append(b.getDescription()).append("\n");
            }
        }
        String h = p(c).getString("hatalar", "");
        return s.append("\nHatalar:\n").append(h.isEmpty() ? "yok" : h).toString();
    }

    private static String surum(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "?";
        }
    }
}
