package app.kaymaz;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Ekranın üstüne çizilen siyahlık: ya tek tek kapakları örter ya da her yeri kapatır. */
final class Perde extends View {
    private static final String[] LAFLAR = {
            "Kaymak yok, burası KAYMAZ!", "O başparmağı yavaşça indir.", "Bir tane daha yok, sıfır tane var.",
            "Az önce 2 saat kurtardın.", "Algoritma ağlıyor şu an.", "Git bir su iç, gel."};
    private final Paint siyah = new Paint();
    private final Paint yazi = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable logo;
    private final int[] konum = new int[2];
    private List<Rect> kutular = new ArrayList<Rect>();
    private volatile List<Hareket> seritler = new ArrayList<Hareket>();
    private boolean tam;
    private String laf = LAFLAR[0];

    Perde(Context c) {
        super(c);
        siyah.setColor(Color.BLACK);
        yazi.setColor(Color.WHITE);
        yazi.setTextAlign(Paint.Align.CENTER);
        yazi.setTypeface(Typeface.DEFAULT_BOLD);
        yazi.setTextSize(20 * getResources().getDisplayMetrics().density);
        logo = c.getDrawable(R.drawable.logo);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    void tam(boolean yeni) {
        if (tam == yeni) return;
        tam = yeni;
        if (tam) laf = LAFLAR[(int) (Math.random() * LAFLAR.length)];
        invalidate();
    }

    void ort(List<Rect> yeni) {
        if (yeni.equals(kutular)) return;
        kutular = yeni;
        invalidate();
    }

    /** Takip iş parçacığından çağrılır. */
    void seritler(List<Hareket> yeni) {
        if (yeni.isEmpty() && seritler.isEmpty()) return;
        seritler = yeni;
        postInvalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (tam) {
            c.drawColor(Color.BLACK);
            int x = getWidth() / 2, y = getHeight() / 2;
            int b = (int) (100 * getResources().getDisplayMetrics().density);
            logo.setBounds(x - b, y - 2 * b, x + b, y);
            logo.draw(c);
            c.drawText(laf, x, y + b / 4f, yazi);
            return;
        }
        getLocationOnScreen(konum);
        c.translate(-konum[0], -konum[1]);
        for (Rect r : kutular) c.drawRect(r, siyah);
        long simdi = SystemClock.uptimeMillis();
        boolean suruyor = false;
        for (Hareket h : seritler) {
            int ust = h.ortUst(simdi), alt = h.ortAlt(simdi);
            if (ust < alt) c.drawRect(h.sol, ust, h.sag, alt, siyah);
            suruyor |= h.hareketli(simdi);
        }
        // Yeni ölçüm gelmese de ekranın kendi hızında tahminle kaymaya devam et.
        if (suruyor) postInvalidateOnAnimation();
    }
}
