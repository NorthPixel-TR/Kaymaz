package app.kaymaz;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.SparseIntArray;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Reels/Shorts/TikTok'u kapatan, Shorts kapaklarını karartan servis.
 * Üç iş parçacığı: tarayıcı neyin nerede olduğunu bulur, {@link Takip} bulunanı kare kare izler,
 * ana iş parçacığı yalnızca çizer. Böylece yavaş tarama çizimi bekletmez.
 */
public class Bekci extends AccessibilityService {
    private static final int EN_COK_OGE = 3000;
    private static final long TARAMA_ARASI = 60, TAM_TARAMA_ARASI = 400, NABIZ = 350;
    private static final long PERDE_SURESI = 900, GERI_ARASI = 600, YENI_OLAY = 3000;

    /** Ayarlarda açık görünse de servis ölmüş olabilir; ekran gerçeği buradan öğrenir. */
    static volatile boolean calisiyor;
    /** Kilidin son kez geri attığı an; "Kilidi dene" düğmesi buna bakar. */
    static volatile long sonKapi;
    private static Bekci ben;

    private final Handler ana = new Handler(Looper.getMainLooper());

    // --- Ana iş parçacığı ---
    private WindowManager wm;
    private Perde perde;
    private boolean perdeEkli, youtubeAcik;
    private long perdeBitis;
    private final Runnable perdeGuncelle = new Runnable() {
        @Override public void run() {
            try {
                perdeGuncelle();
            } catch (RuntimeException e) {
                Rapor.atlatildi(Bekci.this, "perde", e);
            }
        }
    };

    // --- Tarayıcı iş parçacığı ---
    private HandlerThread is;
    private Handler el;
    private Takip takip;
    private final Object planKilidi = new Object();
    private long planlanan;
    private volatile long sonTarama;
    private long sonTamTarama, sonHamle, sonEngel;
    private int deneme;
    private final Rect ekran = new Rect();
    private final List<Aday> adaylar = new ArrayList<Aday>();
    private List<Aday> sonTamAdaylar = new ArrayList<Aday>();
    /** Kart genişliği -> görülen en büyük boy; yarısı ekran dışında kalan kartları tam örtmek için. */
    private final SparseIntArray boylar = new SparseIntArray();
    private static final long BASMA_HAFIZASI = 10000;
    /** KAYMAZ simgesine en son basılı tutulan an. */
    private volatile long sonBasma = -BASMA_HAFIZASI;
    private final Rect menu = new Rect(), simge = new Rect();
    private int menuSayisi;
    private volatile boolean ayarIzleniyor;
    private boolean oynaticiVar, webYoutube;
    private int sayilan;

    private static final class Aday {
        final AccessibilityNodeInfo oge;
        final Rect yer, gorus;
        final boolean baslik;
        Aday(AccessibilityNodeInfo oge, Rect yer, Rect gorus, boolean baslik) {
            this.oge = oge; this.yer = yer; this.gorus = gorus; this.baslik = baslik;
        }
    }

    private final Runnable tarama = new Runnable() {
        @Override public void run() {
            synchronized (planKilidi) { planlanan = 0; }
            try {
                tara();
            } catch (RuntimeException e) {
                // Pencere tarama sırasında kapanabilir; bekçi çökmesin, sonraki turda yine baksın.
                Rapor.atlatildi(Bekci.this, "tarama", e);
                planla(NABIZ);
            }
            sonTarama = SystemClock.uptimeMillis();
        }
    };

    @Override protected void onServiceConnected() {
        Rapor.kur(this);
        // Android aynı servisi yeniden bağlayabilir; eski pencere ve iş parçacıkları artık geçersizdir.
        temizle();
        // Yalnızca bu uygulamalardan olay al; diğerleri (mesajlaşma, banka...) bizi uyandırmaz.
        ben = this;
        izlenenleriAyarla();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        perde = new Perde(this);
        is = new HandlerThread("kaymaz-tarama");
        is.start();
        el = new Handler(is.getLooper());
        takip = new Takip(perde, new Runnable() {
            @Override public void run() { planla(siradakiTarama()); }
        });
        calisiyor = true;
        planla(0);
    }

    /** Kilit kurulunca ya da kaldırılınca ana ekrandan çağrılır (ana iş parçacığı). */
    static void kilitDegisti() {
        if (calisiyor && ben != null) ben.izlenenleriAyarla();
    }

    private void izlenenleriAyarla() {
        AccessibilityServiceInfo bilgi = getServiceInfo();
        if (bilgi == null) return;
        ayarIzleniyor = Kilit.aktif(this);
        bilgi.packageNames = Kurallar.izlenenler(ayarIzleniyor);
        setServiceInfo(bilgi);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!calisiyor) return;
        CharSequence p = e.getPackageName();
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && p != null
                && Kurallar.tamamenYasak(p.toString())) {
            perdeBitis = SystemClock.uptimeMillis() + PERDE_SURESI;
            perdeGuncelle.run();
        }
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED && p != null && Kurallar.anaEkran(p.toString())) {
            boolean biz = kaymaz(e.getContentDescription());
            for (CharSequence y : e.getText()) biz |= kaymaz(y);
            sonBasma = biz ? SystemClock.elapsedRealtime() : -BASMA_HAFIZASI;
        }
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED) takip.uyan();
        planla(siradakiTarama());
    }

    /** Taramalar arka arkaya binmesin: işlemciyi yormak telefonun bizi öldürmesine yol açar. */
    private long siradakiTarama() {
        return Math.max(0, sonTarama + TARAMA_ARASI - SystemClock.uptimeMillis());
    }

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        temizle();
        super.onDestroy();
    }

    @Override public boolean onUnbind(Intent i) {
        temizle();
        return super.onUnbind(i);
    }

    private void temizle() {
        calisiyor = false;
        ben = null;
        if (is != null) {
            is.quit();
            takip.kapat();
            is = null;
        }
        ana.removeCallbacksAndMessages(null);
        perdeyiKaldir();
        youtubeAcik = false;
        perdeBitis = 0;
        synchronized (planKilidi) { planlanan = 0; }
    }

    /** Daha erken bir tarama zaten sıradaysa dokunmaz; böylece kaydırırken tarama hiç ertelenmez. */
    private void planla(long gecikme) {
        synchronized (planKilidi) {
            long zaman = SystemClock.uptimeMillis() + gecikme;
            if (planlanan != 0 && planlanan <= zaman) return;
            el.removeCallbacks(tarama);
            planlanan = zaman;
            el.postAtTime(tarama, zaman);
        }
    }

    // ---------------------------------------------------------------- tarama

    private void tara() {
        DisplayMetrics olcu = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(olcu);
        if (ekran.width() != olcu.widthPixels) boylar.clear();
        ekran.set(0, 0, olcu.widthPixels, olcu.heightPixels);
        adaylar.clear();

        boolean tamZamani = SystemClock.uptimeMillis() - sonTamTarama >= TAM_TARAMA_ARASI;
        boolean kilitli = Kilit.kapali(this), menuAcik = false;
        // Ders modu bitince ayar ekranlarını izlemeyi bırak.
        if (ayarIzleniyor && !Kilit.aktif(this)) ana.post(new Runnable() {
            @Override public void run() { kilitDegisti(); }
        });
        menuSayisi = 0;
        menu.setEmpty();
        simge.setEmpty();
        boolean ilgiliVar = false, yasakVar = false, yt = false;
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
            if (kilitli && Kurallar.kapi(paket)) {
                List<String> yazilar = new ArrayList<String>();
                sayilan = 0;
                boolean ev = Kurallar.anaEkran(paket);
                yaziTopla(kok, yazilar, ev, 0);
                boolean basili = ev && SystemClock.elapsedRealtime() - sonBasma < BASMA_HAFIZASI;
                if (basili && menuSayisi > 0) menuAcik = true;
                if (Kurallar.kapatmaEkrani(paket, yazilar)) {
                    sonKapi = SystemClock.elapsedRealtime();
                    engelle(true, false);
                    ilgiliVar = true;
                }
                // Sürekli değil, olay geldikçe bakılır; yine de geç yüklenen sayfa için bir nabız kalsın.
                if (!Kurallar.anaEkran(paket)) ilgiliVar = true;
                continue;
            }
            if (!Kurallar.ilgili(paket)) continue;
            ilgiliVar = true;
            if (Kurallar.tamamenYasak(paket)) {
                yasakVar = true;
                continue;
            }
            oynaticiVar = false;
            webYoutube = false;
            sayilan = 0;
            if (Kurallar.tarayici(paket)) adresBak(kok, 0);
            boolean ort = Kurallar.youtube(paket) || webYoutube;
            yt |= ort;
            if (!oynaticiVar) hizliBak(kok, paket, ort);
            if (!oynaticiVar && tamZamani && (ort || !Kurallar.tarayici(paket))) {
                sayilan = 0;
                gez(kok, paket, ort, new Rect(ekran), 0);
            }
            if (oynaticiVar) engelle(false, true);
        }
        // Menü ile simge ayrı pencerelerde olabilir; o yüzden bütün pencerelerden sonra karşılaştırılır.
        if (menuSayisi > 1 && !simge.isEmpty() && Kurallar.menuKaymazin(menu.left, menu.right, menu.bottom,
                simge.left, simge.top, simge.right, simge.bottom, ekran.width(), ekran.height())) menuAcik = true;
        if (menuAcik) {
            sonKapi = SystemClock.elapsedRealtime();
            engelle(false, false); // "Geri" menüyü kapatır.
            ilgiliVar = true;      // Kapandığından emin olmak için yeniden bak.
        }
        if (yasakVar) engelle(true, true);

        if (tamZamani) {
            sonTamTarama = SystemClock.uptimeMillis();
            sonTamAdaylar = new ArrayList<Aday>(adaylar);
        } else if (yt) {
            // Hızlı bakış her şeyi bulamayabilir; son tam taramanın bulduklarını da koru.
            for (Aday a : sonTamAdaylar) {
                if (varMi(a.oge)) continue;
                // Kopyasını tazele: asıl öge o sırada Takip tarafından kullanılıyor olabilir.
                AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain(a.oge);
                if (n.refresh() && n.isVisibleToUser() && !sinir(n).isEmpty()) ekle(new Aday(n, sinir(n), a.gorus, a.baslik));
            }
        }
        // Bildirim paneli açıkken panelin üstünü karalama.
        AccessibilityNodeInfo etkin = adaylar.isEmpty() ? null : getRootInActiveWindow();
        if (etkin != null && etkin.getPackageName() != null
                && "com.android.systemui".contentEquals(etkin.getPackageName())) adaylar.clear();
        yayinla(yt, klavyeUstu);

        // İzlenen uygulama açık değilse dur; yeni bir olay bizi uyandırır.
        if (ilgiliVar) planla(NABIZ);
    }

    /** Bütün ağacı gezmeden, tek sorguluk aramalarla bak. */
    private void hizliBak(AccessibilityNodeInfo kok, String paket, boolean ort) {
        for (String id : Kurallar.oynaticiIdleri(paket)) {
            for (AccessibilityNodeInfo n : kok.findAccessibilityNodeInfosByViewId(id)) {
                if (oynaticiMi(n)) {
                    oynaticiVar = true;
                    return;
                }
            }
        }
        if (!ort) return;
        for (AccessibilityNodeInfo n : kok.findAccessibilityNodeInfosByText("short")) {
            if (n.isVisibleToUser() && shorts(n)) adayYap(n, gorusBul(n));
        }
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

    private void gez(AccessibilityNodeInfo n, String paket, boolean ort, Rect gorus, int derinlik) {
        if (n == null || oynaticiVar || derinlik > 60 || sayilan++ > EN_COK_OGE) return;
        if (Kurallar.oynatici(paket, n.getViewIdResourceName()) && oynaticiMi(n)) {
            oynaticiVar = true;
            return;
        }
        if (ort && n.isVisibleToUser() && shorts(n) && adayYap(n, gorus)) return;
        if (ort && n.isScrollable()) gorus = listeyse(n, gorus);
        for (int i = 0; i < n.getChildCount(); i++) gez(n.getChild(i), paket, ort, gorus, derinlik + 1);
    }

    private boolean oynaticiMi(AccessibilityNodeInfo n) {
        if (!n.isVisibleToUser()) return false;
        Rect r = sinir(n);
        return r.height() * 2 > ekran.height() && r.width() * 2 > ekran.width();
    }

    private static boolean shorts(AccessibilityNodeInfo n) {
        return Kurallar.shortsMetni(n.getContentDescription()) || Kurallar.shortsMetni(n.getText());
    }

    /** Dikey liste ise görüş alanını ona daraltır; yatay Shorts rafı (alçak olduğu için) sayılmaz. */
    private Rect listeyse(AccessibilityNodeInfo n, Rect gorus) {
        Rect r = sinir(n);
        return r.height() * 5 > ekran.height() * 2 ? r : gorus;
    }

    private Rect gorusBul(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo u = n.getParent();
        for (int i = 0; u != null && i < 25; i++, u = u.getParent()) {
            if (u.isScrollable()) {
                Rect r = listeyse(u, null);
                if (r != null) return r;
            }
        }
        return new Rect(ekran);
    }

    private boolean adayYap(AccessibilityNodeInfo n, Rect gorus) {
        boolean baslik = Kurallar.shortsBasligi(n.getContentDescription()) || Kurallar.shortsBasligi(n.getText());
        AccessibilityNodeInfo ust = n.isClickable() ? null : n.getParent();
        if (ust != null && ust.isClickable()) n = ust;
        Rect r = sinir(n);
        // Neredeyse tüm ekranı kaplayan bir şey kapak değildir.
        if (r.isEmpty() || (long) r.width() * r.height() * 100 >= (long) ekran.width() * ekran.height() * 85) return false;
        ekle(new Aday(n, r, gorus, baslik));
        return true;
    }

    private boolean varMi(AccessibilityNodeInfo n) {
        for (Aday b : adaylar) if (b.oge.equals(n)) return true;
        return false;
    }

    private void ekle(Aday a) {
        if (varMi(a.oge)) return;
        for (Aday b : adaylar) if (b.yer.contains(a.yer)) return;
        adaylar.add(a);
    }

    private Rect sinir(AccessibilityNodeInfo n) {
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (!r.intersect(ekran)) r.setEmpty();
        return r;
    }

    // ---------------------------------------------------------------- satırlara ayırma

    private void yayinla(final boolean yt, int klavyeUstu) {
        long an = SystemClock.uptimeMillis();
        final List<Rect> kutular = new ArrayList<Rect>();
        List<Aday> basliklar = new ArrayList<Aday>();
        List<List<Aday>> satirlar = new ArrayList<List<Aday>>();
        Collections.sort(adaylar, new Comparator<Aday>() {
            @Override public int compare(Aday a, Aday b) { return Integer.compare(a.yer.top, b.yer.top); }
        });
        for (Aday a : adaylar) {
            if (a.baslik) {
                // Raf başlığı ekran boyuncadır; dar olanlar alt menüdeki gibi sabit düğmelerdir.
                if (a.yer.width() * 10 > ekran.width() * 6) basliklar.add(a);
                else if (a.yer.top < klavyeUstu) kutular.add(a.yer);
                continue;
            }
            List<Aday> yeri = null;
            for (List<Aday> s : satirlar) {
                Rect b = s.get(0).yer;
                int kesisim = Math.min(b.bottom, a.yer.bottom) - Math.max(b.top, a.yer.top);
                if (kesisim * 2 > Math.min(b.height(), a.yer.height())) yeri = s;
            }
            if (yeri == null) satirlar.add(yeri = new ArrayList<Aday>());
            yeri.add(a);
        }

        List<Takip.Serit> seritler = new ArrayList<Takip.Serit>();
        for (List<Aday> s : satirlar) {
            Rect yer = new Rect(s.get(0).yer), gorus = s.get(0).gorus;
            int boy = 0;
            List<AccessibilityNodeInfo> ogeler = new ArrayList<AccessibilityNodeInfo>();
            for (Aday a : s) {
                yer.union(a.yer);
                boy = Math.max(boy, kartBoyu(a));
                ogeler.add(a.oge);
            }
            int ustPay = 0;
            for (int i = basliklar.size() - 1; i >= 0; i--) {
                int fark = yer.top - basliklar.get(i).yer.top;
                if (fark >= 0 && fark < boy) {
                    ustPay = Math.max(ustPay, fark);
                    basliklar.remove(i);
                }
            }
            // Raf satırıysa kart aralarından da görüntü sızmasın diye boydan boya ört.
            boolean raf = s.size() > 1 || ustPay > 0;
            Rect ilk = s.get(0).yer;
            seritler.add(serit(ogeler, raf ? gorus.left : yer.left, raf ? gorus.right : yer.right,
                    ilk, boy, ustPay, 0, gorus, klavyeUstu, an));
        }
        // Kartları henüz görünmeyen başlık: altını şimdiden ört.
        for (Aday a : basliklar) {
            int alt = 0;
            for (int i = 0; i < boylar.size(); i++) alt = Math.max(alt, boylar.valueAt(i));
            boolean altta = a.yer.bottom + ekran.height() / 5 > a.gorus.bottom;
            seritler.add(serit(new ArrayList<AccessibilityNodeInfo>(Collections.singletonList(a.oge)),
                    a.gorus.left, a.gorus.right, a.yer, a.yer.height(), 0,
                    altta ? (alt > 0 ? alt : ekran.width() / 3) : 0, a.gorus, klavyeUstu, an));
        }
        takip.yerlestir(seritler);
        ana.post(new Runnable() {
            @Override public void run() {
                if (!calisiyor) return;
                youtubeAcik = yt;
                perde.ort(kutular);
                perdeGuncelle.run();
            }
        });
    }

    private Takip.Serit serit(List<AccessibilityNodeInfo> ogeler, int sol, int sag, Rect ilk, int boy,
                              int ustPay, int altPay, Rect gorus, int klavyeUstu, long an) {
        int alt = Math.min(gorus.bottom, klavyeUstu);
        return new Takip.Serit(ogeler, new Hareket(sol, sag, boy, ustPay, altPay, gorus.top, alt,
                Hareket.gercekUst(ilk.top, ilk.bottom, gorus.top, gorus.bottom, boy), 0, an));
    }

    private int kartBoyu(Aday a) {
        int g = a.yer.width(), boy = a.yer.height();
        if (!Hareket.kirpik(a.yer.top, a.yer.bottom, a.gorus.top, a.gorus.bottom)) {
            boylar.put(g, boy);
            return boy;
        }
        int bilinen = boylar.get(g, 0);
        // Yandan kırpık kartın genişliği yanıltır; tahmini yalnızca dar kartlar için yap.
        if (bilinen == 0 && g * 2 < ekran.width()) bilinen = g * 16 / 9;
        return Math.max(boy, bilinen);
    }

    // ---------------------------------------------------------------- engelleme ve perde

    private void yaziTopla(AccessibilityNodeInfo n, List<String> l, boolean ev, int derinlik) {
        if (n == null || derinlik > 40 || sayilan++ > 800) return;
        if (n.getText() != null) l.add(n.getText().toString());
        if (n.getContentDescription() != null) l.add(n.getContentDescription().toString());
        if (ev && n.isVisibleToUser()) {
            boolean yazi = Kurallar.menuYazisi(n.getText());
            if (yazi || Kurallar.menuYazisi(n.getContentDescription())) {
                menu.union(sinir(n));
                menuSayisi++;
            } else if (kaymaz(n.getText()) || kaymaz(n.getContentDescription())) {
                simge.set(sinir(n));
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) yaziTopla(n.getChild(i), l, ev, derinlik + 1);
    }

    private static boolean kaymaz(CharSequence s) { return s != null && s.toString().trim().equalsIgnoreCase("KAYMAZ"); }

    private void engelle(boolean dogrudanAnaEkran, boolean say) {
        long simdi = SystemClock.uptimeMillis();
        ana.post(new Runnable() {
            @Override public void run() {
                perdeBitis = SystemClock.uptimeMillis() + PERDE_SURESI;
                perdeGuncelle.run();
            }
        });
        if (simdi - sonHamle < GERI_ARASI) return;
        if (simdi - sonEngel > YENI_OLAY) {
            if (say) Sayac.artir(this);
            deneme = 0;
        }
        sonEngel = simdi;
        sonHamle = simdi;
        // Önce kibarca "geri"; iki kez işe yaramazsa ana ekrana postala.
        performGlobalAction(dogrudanAnaEkran || deneme >= 2 ? GLOBAL_ACTION_HOME : GLOBAL_ACTION_BACK);
        deneme++;
    }

    private void perdeGuncelle() {
        if (!calisiyor) return; // Servis kapandıktan sonra pencere açmaya çalışmak çökertir.
        long kalan = perdeBitis - SystemClock.uptimeMillis();
        ana.removeCallbacks(perdeGuncelle);
        perde.tam(kalan > 0);
        if (kalan > 0) ana.postDelayed(perdeGuncelle, kalan + 1);
        // YouTube açıkken perde hep hazır bekler; raf görününce pencere açma gecikmesi olmaz.
        if (kalan > 0 || youtubeAcik) perdeyiGoster();
        else perdeyiKaldir();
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
        try {
            wm.removeViewImmediate(perde);
        } catch (IllegalArgumentException e) {
            // Servis koparken pencereyi Android bizden önce kaldırmış olabilir; istediğimiz de buydu.
        }
    }
}
