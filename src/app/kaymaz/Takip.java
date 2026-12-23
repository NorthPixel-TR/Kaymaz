package app.kaymaz;

import android.graphics.Rect;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;

/** Bulunan Shorts satırlarını her karede izler. Satır başına tek öge sorulduğu için hızlıdır. */
final class Takip implements Choreographer.FrameCallback {
    private static final long SAKIN_ARALIK = 40, GIZLI_ARALIK = 200, SAKINLESME = 500;

    /** Bir satır: konumu ve onu ölçmek için sorulabilecek ögeler. */
    static final class Serit {
        final List<AccessibilityNodeInfo> ogeler;
        Hareket h;
        boolean gizli;
        Serit(List<AccessibilityNodeInfo> ogeler, Hareket h) { this.ogeler = ogeler; this.h = h; }
    }

    private final HandlerThread is = new HandlerThread("kaymaz-takip", android.os.Process.THREAD_PRIORITY_DISPLAY);
    private final Handler el;
    private final Perde perde;
    private final Runnable kayipVar;
    private List<Serit> seritler = new ArrayList<Serit>();
    private long sonHareket;
    private boolean kareBekliyor;
    private final Runnable sakinTur = new Runnable() {
        @Override public void run() { kareIste(); }
    };

    Takip(Perde perde, Runnable kayipVar) {
        this.perde = perde;
        this.kayipVar = kayipVar;
        is.start();
        el = new Handler(is.getLooper());
    }

    void kapat() { is.quitSafely(); }

    void yerlestir(final List<Serit> yeni) {
        el.post(new Runnable() {
            @Override public void run() {
                for (Serit y : yeni) {
                    for (Serit e : seritler) {
                        // Tarama yavaştır; aynı satırın kare kare ölçülen konumu ve hızı daha tazedir.
                        if (ortak(y, e) && y.h.an - e.h.an < 300) {
                            y.gizli = e.gizli;
                            y.h = new Hareket(y.h.sol, y.h.sag, y.h.boy, y.h.ustPay, y.h.altPay,
                                    y.h.gorusUst, y.h.gorusAlt, e.h.ust, e.h.hiz, e.h.an);
                        }
                    }
                }
                seritler = yeni;
                yayinla();
                kareIste();
            }
        });
    }

    /** Kaydırma olayı geldi: tam hıza çık. */
    void uyan() {
        el.post(new Runnable() {
            @Override public void run() {
                sonHareket = SystemClock.uptimeMillis();
                kareIste();
            }
        });
    }

    private static boolean ortak(Serit a, Serit b) {
        for (AccessibilityNodeInfo n : a.ogeler) if (b.ogeler.contains(n)) return true;
        return false;
    }

    private void kareIste() {
        el.removeCallbacks(sakinTur);
        if (kareBekliyor || seritler.isEmpty()) return;
        kareBekliyor = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void doFrame(long zaman) {
        kareBekliyor = false;
        try {
            izle();
        } catch (RuntimeException e) {
            // Bir satır izlenemedi diye bütün koruma çökmesin; tarama satırları yeniden bulur.
            Rapor.atlatildi(perde.getContext(), "takip", e);
            seritler = new ArrayList<Serit>();
            yayinla();
            kayipVar.run();
        }
    }

    private void izle() {
        boolean kayip = false;
        for (int i = seritler.size() - 1; i >= 0; i--) {
            if (!olc(seritler.get(i))) {
                seritler.remove(i);
                kayip = true;
            }
        }
        yayinla();
        if (kayip) kayipVar.run();
        if (seritler.isEmpty()) return;
        if (SystemClock.uptimeMillis() - sonHareket < SAKINLESME) kareIste();
        else el.postDelayed(sakinTur, hepsiGizli() ? GIZLI_ARALIK : SAKIN_ARALIK);
    }

    private boolean hepsiGizli() {
        for (Serit s : seritler) if (!s.gizli) return false;
        return true;
    }

    private boolean olc(Serit s) {
        int gorunmeyen = 0;
        while (gorunmeyen < s.ogeler.size()) {
            AccessibilityNodeInfo n = s.ogeler.get(0);
            long once = SystemClock.uptimeMillis();
            boolean var;
            try {
                var = n.refresh();
            } catch (RuntimeException e) {
                var = false; // Öge o sırada yok olmuş olabilir; sıradakini dene.
            }
            if (!var) {
                s.ogeler.remove(0);
                continue;
            }
            if (!n.isVisibleToUser()) {
                // Yana kaymış olabilir; satırdaki sıradaki karta sor.
                s.ogeler.add(s.ogeler.remove(0));
                gorunmeyen++;
                continue;
            }
            s.gizli = false;
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            long an = (once + SystemClock.uptimeMillis()) / 2;
            int ust = Hareket.gercekUst(r.top, r.bottom, s.h.gorusUst, s.h.gorusAlt, s.h.boy);
            if (ust != s.h.ust) sonHareket = an;
            s.h = s.h.olc(ust, an);
            return true;
        }
        s.gizli = true;
        return !s.ogeler.isEmpty();
    }

    private void yayinla() {
        List<Hareket> l = new ArrayList<Hareket>();
        for (Serit s : seritler) if (!s.gizli) l.add(s.h);
        perde.seritler(l);
    }
}
