package com.portalgun;

import java.util.HashMap;
import java.util.Map;

/** Istemcide silah animasyonlari icin ortak durum (sunucuda kullanilmaz). */
public final class GunState {
    private GunState() {
    }

    public static long lastFireTick = -1000L;
    public static int lastFireColor = 0;
    public static double ringAngle = 0.0;
    public static double ringSpeed = 5.0;
    public static boolean violetActive = false;
    public static boolean pinkActive = false;

    /** Ust panele bakma animasyonu (0 = normal, 1 = panel kameraya donuk). */
    public static float screenAnim = 0.0F;
    public static float screenAnimPrev = 0.0F;

    /** Ust paneldeki dugmelerin ekran (GUI) koordinatlari: [0] = Overdrive, [1] = Portallari Kapat, [2] = Ekrani Kapat. {x0, y0, x1, y1} */
    public static final int BUTTONS = 3;
    public static final float[][] RECTS = new float[BUTTONS][4];
    public static final boolean[] RECT_VALID = new boolean[BUTTONS];

    /** Portal durumu sunucudan en son ne zaman arttı (panel parlamasi icin, ms). */
    public static long stateChangeMs = 0L;

    public static int activeCount() {
        return (violetActive ? 1 : 0) + (pinkActive ? 1 : 0);
    }

    public static void invalidateRects() {
        for (int i = 0; i < BUTTONS; i++) {
            RECT_VALID[i] = false;
        }
    }

    public static int hover = -1;
    /** Son tiklanan dugme ve oyun tiki (basilma animasyonu icin). */
    public static int pressIndex = -1;
    public static long pressTime = -1000L;

    /** Diger oyuncularin atis zamanlari (varlik no -> oyun tiki); 3. sahis geri tepmesi icin. */
    private static final Map<Integer, Long> FIRED = new HashMap<>();

    // --- Atis animasyonu zamanlamasi: animasyon, atistan SONRA cizilen ilk karede tam sifirdan baslar
    // (tik ortasinda gelen tiklamada animasyon ortadan baslayip "sicramasin" diye).
    private static boolean firePending = false;
    private static double fireAnimStart = 0.0;

    public static void fired(long gameTime, int color) {
        lastFireTick = gameTime;
        lastFireColor = color;
        firePending = true;
    }

    public static void markFired(int entityId, long gameTime) {
        FIRED.put(entityId, gameTime);
    }

    public static void prune(long now) {
        FIRED.values().removeIf(t -> now - t > 100L);
    }

    /** Atistan beri gecen sure (tik, kesirli). Atis yoksa -1. Yalnizca cizim karesinde (kesirli 'now' ile) cagrilir. */
    private static double age(double now) {
        if (lastFireTick < 0L) {
            return -1.0;
        }
        if (firePending) {
            firePending = false;
            fireAnimStart = now;
        }
        return now - fireAnimStart;
    }

    /** Tik tabanli (tamsayi 'now') parlama/hiz egrisi: halka hizi gibi mantik icin. 1 = az once ateslendi. */
    public static float fireK(double now) {
        return decay(now - lastFireTick);
    }

    /** Cizim icin yumusak parlama sonumu. */
    public static float fireKSmooth(double now) {
        return decay(age(now));
    }

    /**
     * Geri tepme egrisi: cok hizli ve sert bir geri vurus (ease-out), ardindan sonumlu salinim ile yerine oturur
     * (hafif one asiri salinim -> negatif deger). Overdrive'da %30 daha hizli ve sert.
     */
    public static float recoilK(double now, boolean overdrive) {
        return recoilFrom(age(now), overdrive ? 1.3 : 1.0);
    }

    public static float recoilKFor(int entityId, double now) {
        Long t = FIRED.get(entityId);
        return t == null ? 0.0F : recoilFrom(now - t, 1.0);
    }

    /** Ust kizak: geriye hizla gider, kisa sure orada kalir, sonra yumusakca (ease-in-out) yerine doner. */
    public static float slideK(double now, boolean overdrive) {
        double t = age(now) * (overdrive ? 1.3 : 1.0);
        if (age(now) < 0.0) {
            return 0.0F;
        }
        if (t < 0.5) {
            return smooth(t / 0.5);
        }
        if (t < 1.2) {
            return 1.0F;
        }
        if (t < 5.0) {
            return 1.0F - smooth((t - 1.2) / 3.8);
        }
        return 0.0F;
    }

    /** Namlu ucu patlamasi: neredeyse aninda tepe, 3-4 tikte soner. */
    public static float flashK(double now) {
        double t = age(now);
        if (t < 0.0) {
            return 0.0F;
        }
        if (t < 0.25) {
            return (float) (t / 0.25);
        }
        return (float) Math.exp(-(t - 0.25) * 0.9);
    }

    private static float recoilFrom(double age, double speed) {
        double t = age * speed;
        if (age < 0.0 || t < 0.0) {
            return 0.0F;
        }
        if (t < 1.0) {
            double u = 1.0 - t;
            return (float) (1.0 - u * u * u); // ease-out cubic: sert vurus
        }
        double u = t - 1.0;
        return (float) (Math.exp(-0.55 * u) * Math.cos(0.9 * u)); // sonumlu oturma
    }

    private static float smooth(double x) {
        double c = Math.max(0.0, Math.min(1.0, x));
        return (float) (c * c * (3.0 - 2.0 * c));
    }

    private static float decay(double age) {
        if (age < 0.0) {
            return 0.0F;
        }
        return (float) Math.max(0.0, 1.0 - age / 10.0);
    }
}
