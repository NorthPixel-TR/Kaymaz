package app.kaymaz;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;

/** Ekranı izleyip Reels/Shorts/TikTok'u kapatan, Shorts kapaklarını karartan servis. */
public class Bekci extends AccessibilityService {
    private static final int EN_COK_OGE = 3000;
    private static final long TARAMA_ARASI = 50, NABIZ = 350, PERDE_SURESI = 900, GERI_ARASI = 600, YENI_OLAY = 3000;

    private final Handler el = new Handler(Looper.getMainLooper());
    private final Runnable tarama = new Runnable() {
        @Override public void run() {
            try {
                tara();
            } catch (RuntimeException e) {
                // Pencere tarama sırasında kapanabilir; bekçi çökmesin, sonraki turda yine baksın.
                Log.w("KAYMAZ", "tarama atlandi", e);
                planla(NABIZ);
            }
        }
    };
    private WindowManager wm;
    private Perde perde;
    private boolean perdeEkli;
    private long planlanan, sonTarama, perdeBitis, sonHamle, sonEngel;
    private int deneme;

    // Bir taramanın sonuçları
    private final List<Rect> kutular = new ArrayList<Rect>();
    private final Rect ekran = new Rect();
    private boolean oynaticiVar, webYoutube;
    private int sayilan;

    @Override protected void onServiceConnected() {
        // Yalnızca bu uygulamalardan olay al; diğerleri (mesajlaşma, banka...) bizi uyandırmaz.
        AccessibilityServiceInfo bilgi = getServiceInfo();
        bilgi.packageNames = Kurallar.izlenenler();
        setServiceInfo(bilgi);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        perde = new Perde(this);
        planla(0);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        CharSequence p = e.getPackageName();
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && p != null
                && Kurallar.tamamenYasak(p.toString())) {
            perdeyiCek();
        }
        planla(Math.max(0, sonTarama + TARAMA_ARASI - SystemClock.uptimeMillis()));
    }

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        el.removeCallbacksAndMessages(null);
        perdeyiKaldir();
        super.onDestroy();
    }

    /** Daha erken bir tarama zaten sıradaysa dokunmaz; böylece kaydırırken tarama hiç ertelenmez. */
    private void planla(long gecikme) {
        if (perde == null) return;
        long zaman = SystemClock.uptimeMillis() + gecikme;
        if (planlanan != 0 && planlanan <= zaman) return;
        el.removeCallbacks(tarama);
        planlanan = zaman;
        el.postAtTime(tarama, zaman);
    }

    private void tara() {
        planlanan = 0;
        sonTarama = SystemClock.uptimeMillis();
        kutular.clear();
        DisplayMetrics olcu = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(olcu);
        ekran.set(0, 0, olcu.widthPixels, olcu.heightPixels);

        boolean ilgiliVar = false, yasakVar = false;
        int klavyeUstu = Integer.MAX_VALUE;
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                Rect k = new Rect();
                w.getBoundsInScreen(k);
                klavyeUstu = k.top;
            }
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo kok = w.getRoot();
            if (kok == null || kok.getPackageName() == null) continue;
            String paket = kok.getPackageName().toString();
            if (!Kurallar.ilgili(paket)) continue;
            ilgiliVar = true;
            if (Kurallar.tamamenYasak(paket)) {
                yasakVar = true;
                continue;
            }
            oynaticiVar = false;
            sayilan = 0;
            webYoutube = false;
            if (Kurallar.tarayici(paket)) adresBak(kok, 0);
            if (!oynaticiVar && (!Kurallar.tarayici(paket) || webYoutube)) {
                sayilan = 0;
                gez(kok, paket, Kurallar.youtube(paket) || webYoutube, 0);
            }
            if (oynaticiVar) engelle(false);
        }
        if (yasakVar) engelle(true);

        long simdi = SystemClock.uptimeMillis();
        if (simdi < perdeBitis) {
            perdeyiGoster();
            perde.tamKapat();
        } else {
            // Bildirim paneli açıkken panelin üstünü karalama.
            AccessibilityNodeInfo etkin = kutular.isEmpty() ? null : getRootInActiveWindow();
            boolean panel = etkin != null && "com.android.systemui".contentEquals(
                    etkin.getPackageName() == null ? "" : etkin.getPackageName());
            List<Rect> son = new ArrayList<Rect>();
            for (Rect r : kutular) {
                r.bottom = Math.min(r.bottom, klavyeUstu);
                if (!panel && r.top < r.bottom) son.add(r);
            }
            if (son.isEmpty()) {
                perdeyiKaldir();
            } else {
                perde.ort(son);
                perdeyiGoster();
            }
        }
        // İzlenen uygulama açık değilse dur; yeni bir olay bizi uyandırır.
        if (ilgiliVar || perdeEkli) planla(NABIZ);
    }

    private void adresBak(AccessibilityNodeInfo n, int derinlik) {
        if (n == null || oynaticiVar || webYoutube || derinlik > 25 || sayilan++ > 400) return;
        if (Kurallar.adresCubugu(n.getViewIdResourceName())) {
            // Kullanıcı adres yazarken karışma, sayfa açılınca bak.
            if (!n.isFocused()) {
                if (Kurallar.yasakAdres(n.getText())) oynaticiVar = true;
                else if (Kurallar.youtubeAdresi(n.getText())) webYoutube = true;
            }
            return;
        }
        if ("android.webkit.WebView".contentEquals(n.getClassName() == null ? "" : n.getClassName())) return;
        for (int i = 0; i < n.getChildCount(); i++) adresBak(n.getChild(i), derinlik + 1);
    }

    private void gez(AccessibilityNodeInfo n, String paket, boolean ort, int derinlik) {
        if (n == null || oynaticiVar || derinlik > 60 || sayilan++ > EN_COK_OGE) return;
        if (Kurallar.oynatici(paket, n.getViewIdResourceName()) && n.isVisibleToUser()) {
            Rect r = sinir(n);
            if (r.height() * 2 > ekran.height() && r.width() * 2 > ekran.width()) {
                oynaticiVar = true;
                return;
            }
        }
        if (ort && n.isVisibleToUser()
                && (Kurallar.shortsMetni(n.getContentDescription()) || Kurallar.shortsMetni(n.getText()))) {
            Rect r = sinir(n);
            AccessibilityNodeInfo ust = n.isClickable() ? null : n.getParent();
            if (ust != null && ust.isClickable()) r.union(sinir(ust));
            // Neredeyse tüm ekranı kaplayan bir şey kapak değildir.
            if (!r.isEmpty() && (long) r.width() * r.height() * 100 < (long) ekran.width() * ekran.height() * 85) {
                kutular.add(r);
                return;
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) gez(n.getChild(i), paket, ort, derinlik + 1);
    }

    private Rect sinir(AccessibilityNodeInfo n) {
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (!r.intersect(ekran)) r.setEmpty();
        return r;
    }

    private void engelle(boolean dogrudanAnaEkran) {
        long simdi = SystemClock.uptimeMillis();
        perdeyiCek();
        if (simdi - sonHamle < GERI_ARASI) return;
        if (simdi - sonEngel > YENI_OLAY) {
            Sayac.artir(this);
            deneme = 0;
        }
        sonEngel = simdi;
        sonHamle = simdi;
        // Önce kibarca "geri"; iki kez işe yaramazsa ana ekrana postala.
        performGlobalAction(dogrudanAnaEkran || deneme >= 2 ? GLOBAL_ACTION_HOME : GLOBAL_ACTION_BACK);
        deneme++;
    }

    private void perdeyiCek() {
        if (perde == null) return;
        perdeBitis = SystemClock.uptimeMillis() + PERDE_SURESI;
        perde.tamKapat();
        perdeyiGoster();
    }

    private void perdeyiGoster() {
        if (perdeEkli) return;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 30) {
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        wm.addView(perde, lp);
        perdeEkli = true;
    }

    private void perdeyiKaldir() {
        if (!perdeEkli) return;
        perdeEkli = false;
        wm.removeViewImmediate(perde);
    }
}
