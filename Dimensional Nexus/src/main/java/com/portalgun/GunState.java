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

    public static void fired(long gameTime, int color) {
        lastFireTick = gameTime;
        lastFireColor = color;
    }

    public static void markFired(int entityId, long gameTime) {
        FIRED.put(entityId, gameTime);
    }

    public static void prune(long now) {
        FIRED.values().removeIf(t -> now - t > 100L);
    }

    /** 1 = az once ateslendi, 0 = sakin. Parlama/enerji efektleri icin dogrusal sonum. */
    public static float fireK(double now) {
        double age = now - lastFireTick;
        if (age < 0.0) {
            return 0.0F;
        }
        return (float) Math.max(0.0, 1.0 - age / 10.0);
    }

    /** Geri tepme egrisi: hizli geri vurus, sonra yumusak donus. */
    public static float recoilK(double now) {
        return recoilFrom(now - lastFireTick);
    }

    public static float recoilKFor(int entityId, double now) {
        Long t = FIRED.get(entityId);
        return t == null ? 0.0F : recoilFrom(now - t);
    }

    private static float recoilFrom(double age) {
        if (age < 0.0) {
            return 0.0F;
        }
        if (age < 1.5) {
            return (float) Math.sin(age / 1.5 * Math.PI / 2.0);
        }
        return (float) Math.exp(-(age - 1.5) * 0.32);
    }
}
