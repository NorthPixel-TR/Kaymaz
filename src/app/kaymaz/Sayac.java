package app.kaymaz;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;

/** Telefonda tutulan basit engelleme sayacı. */
final class Sayac {
    private Sayac() {}
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("sayac", Context.MODE_PRIVATE); }

    static void artir(Context c) {
        p(c).edit().putInt("toplam", toplam(c) + 1).putInt("bugun", bugun(c) + 1)
                .putString("gun", LocalDate.now().toString()).apply();
    }
    static int toplam(Context c) { return p(c).getInt("toplam", 0); }
    static int bugun(Context c) {
        return LocalDate.now().toString().equals(p(c).getString("gun", "")) ? p(c).getInt("bugun", 0) : 0;
    }
}
