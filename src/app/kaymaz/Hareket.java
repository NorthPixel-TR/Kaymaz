package app.kaymaz;

/**
 * Kayan bir Shorts satırının dikey konumu. Ölçümler arasında konumu hızından tahmin eder.
 * Android'e bağımlı değildir, test edilebilir.
 */
final class Hareket {
    /** Ölçümün eskiliğine eklenen pay: cevabın gelmesi ve siyahlığın ekrana çıkması zaman alır. */
    static final long GECIKME = 32;
    private static final long EN_UZUN_TAHMIN = 160, DURMA = 250;
    private static final float EN_YUKSEK_HIZ = 15f;

    final int sol, sag, boy, ustPay, altPay, gorusUst, gorusAlt;
    final int ust;
    final float hiz; // piksel/ms
    final long an;

    Hareket(int sol, int sag, int boy, int ustPay, int altPay, int gorusUst, int gorusAlt, int ust, float hiz, long an) {
        this.sol = sol; this.sag = sag; this.boy = boy; this.ustPay = ustPay; this.altPay = altPay;
        this.gorusUst = gorusUst; this.gorusAlt = gorusAlt; this.ust = ust; this.hiz = hiz; this.an = an;
    }

    /** Android kartın görünen kısmını bildirir; kırpılmamış kenardan gerçek üst kenarı bulur. */
    static int gercekUst(int ust, int alt, int gorusUst, int gorusAlt, int boy) {
        if (ust > gorusUst + 2) return ust;
        if (alt < gorusAlt - 2) return alt - boy;
        return ust;
    }

    static boolean kirpik(int ust, int alt, int gorusUst, int gorusAlt) {
        return ust <= gorusUst + 2 || alt >= gorusAlt - 2;
    }

    Hareket olc(int yeniUst, long simdi) {
        long fark = simdi - an;
        float h = fark <= 0 ? hiz : fark > DURMA ? 0 : (yeniUst - ust) / (float) fark;
        h = Math.max(-EN_YUKSEK_HIZ, Math.min(EN_YUKSEK_HIZ, h));
        return new Hareket(sol, sag, boy, ustPay, altPay, gorusUst, gorusAlt, yeniUst, h, simdi);
    }

    boolean hareketli(long simdi) { return Math.abs(hiz) > 0.02f && simdi - an < DURMA; }

    private int kayma(long simdi) {
        return hareketli(simdi) ? Math.round(hiz * Math.min(EN_UZUN_TAHMIN, simdi - an + GECIKME)) : 0;
    }
    /** Ölçülen ve tahmin edilen konumların ikisini de kapsar; eksik örtmektense biraz fazla örter. */
    int ortUst(long simdi) { return Math.max(gorusUst, ust - ustPay + Math.min(0, kayma(simdi))); }
    int ortAlt(long simdi) { return Math.min(gorusAlt, ust + boy + altPay + Math.max(0, kayma(simdi))); }
}
