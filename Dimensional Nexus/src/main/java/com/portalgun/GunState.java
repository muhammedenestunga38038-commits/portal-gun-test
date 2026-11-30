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

    /** Dijital ekran acilirken silahin yaklasma animasyonu (0 = normal, 1 = ekrana bakiliyor). */
    public static float screenAnim = 0.0F;
    public static float screenAnimPrev = 0.0F;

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

    /** 1 = az once ateslendi, 0 = sakin. Yaklasik yarim saniyede soner. */
    public static float fireK(double now) {
        return decay(now - lastFireTick);
    }

    public static float fireKFor(int entityId, double now) {
        Long t = FIRED.get(entityId);
        return t == null ? 0.0F : decay(now - t);
    }

    private static float decay(double age) {
        if (age < 0.0) {
            return 0.0F;
        }
        return (float) Math.max(0.0, 1.0 - age / 10.0);
    }
}
