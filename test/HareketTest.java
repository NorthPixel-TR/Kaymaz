package app.kaymaz;
/** Kaydırma benzetimi: raf ekrandan akarken kaç piksel açıkta kalıyor? */
public class HareketTest {
    static final int VU = 82, VA = 680, BOY = 152;
    static double y(double t) { // hızlanan, yavaşlayan, yön değiştiren kaydırma
        return 380 + 330 * Math.sin(t / 330.0) * Math.cos(t / 1900.0);
    }
    static int[] kirp(double y) { return new int[]{(int) Math.max(VU, Math.min(VA, y)), (int) Math.max(VU, Math.min(VA, y + BOY))}; }
    static double acik(int gecikme, int aralik, boolean tahmin) {
        Hareket h = new Hareket(0, 430, BOY, 0, 0, VU, VA, (int) y(0), 0, 0);
        double toplam = 0; int kare = 0;
        for (int t = 1; t < 8000; t++) {
            if (t % aralik == 0 && t > gecikme) {
                int[] k = kirp(y(t - gecikme));
                if (k[0] < k[1]) h = h.olc(Hareket.gercekUst(k[0], k[1], VU, VA, BOY), t - gecikme);
            }
            if (t % 16 != 0 || t < 300) continue;
            int[] g = kirp(y(t));
            int u = tahmin ? h.ortUst(t) : Math.max(VU, h.ust), a = tahmin ? h.ortAlt(t) : Math.min(VA, h.ust + BOY);
            toplam += (g[1] - g[0]) - Math.max(0, Math.min(g[1], a) - Math.max(g[0], u)); kare++;
        }
        return toplam / kare / BOY * 100;
    }
    static void d(boolean b, String s) { if (!b) throw new AssertionError(s); }
    public static void main(String[] x) {
        d(Hareket.gercekUst(82, 150, 82, 680, 152) == -2, "ustten kirpik");
        d(Hareket.gercekUst(600, 680, 82, 680, 152) == 600, "alttan kirpik");
        Hareket s = new Hareket(0, 1, 100, 0, 0, 0, 999, 50, 0, 0).olc(50, 16);
        d(s.ortUst(20) == 50 && s.ortAlt(20) == 150, "dururken tam oturmali");
        Hareket dur = new Hareket(0, 1, 100, 0, 0, 0, 999, 50, 0, 0).olc(90, 16);
        d(dur.ortUst(2000) == 90 && dur.ortAlt(2000) == 190, "olcum kesilince sonsuza kadar kaymamali");
        double eski = acik(100, 300, false), yeni = acik(20, 33, true), yavas = acik(40, 66, true);
        System.out.printf("acikta kalan kapak: eski %%%.1f, yeni %%%.1f, yavas cihazda yeni %%%.1f%n", eski, yeni, yavas);
        d(yeni < 2 && yavas < 5 && eski > 20, "benzetim");
    }
}
