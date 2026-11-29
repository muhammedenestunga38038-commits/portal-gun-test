package com.portalgun;

/** Istemci tarafinda silah animasyonlari icin ortak durum (sunucuda kullanilmaz). */
public final class GunState {
    private GunState() {
    }

    public static long lastFireTick = -1000L;
    public static int lastFireColor = 0;
    public static double ringAngle = 0.0;
    public static double ringSpeed = 5.0;
    public static boolean violetActive = false;
    public static boolean pinkActive = false;

    public static void fired(long gameTime, int color) {
        lastFireTick = gameTime;
        lastFireColor = color;
    }

    /** 1 = az once ateslendi, 0 = sakin. Yaklasik yarim saniyede soner. */
    public static float fireK(double now) {
        double age = now - lastFireTick;
        if (age < 0.0) {
            return 0.0F;
        }
        return (float) Math.max(0.0, 1.0 - age / 10.0);
    }
}
