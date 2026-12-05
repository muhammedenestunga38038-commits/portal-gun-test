package com.portalgun;

/** Nexus Sword istemci animasyon durumu (sunucuda kullanilmaz). */
public final class SwordState {
    private SwordState() {
    }

    public static double ringAngle = 0.0;
    public static double ringSpeed = 4.0;
    public static long lastCastTick = -1000L;

    // Animasyon, ozel saldiridan SONRA cizilen ilk karede sifirdan baslar (ortadan baslayip sicramasin)
    private static boolean castPending = false;
    private static double castStart = 0.0;

    public static void cast(long gameTime) {
        lastCastTick = gameTime;
        castPending = true;
    }

    private static double age(double now) {
        if (lastCastTick < 0L) {
            return -1.0;
        }
        if (castPending) {
            castPending = false;
            castStart = now;
        }
        return now - castStart;
    }

    /** Tik tabanli parlama (halka hizi icin). */
    public static float flareTick(long now) {
        double t = now - lastCastTick;
        if (t < 0.0 || t > 20.0) {
            return 0.0F;
        }
        return t < 6.0 ? 1.0F : (float) Math.exp(-(t - 6.0) * 0.35);
    }

    /** Kilicin elde egilme acisi (derece): once geriye/yukari kurulur, sonra hizla one savrulur, sonra yerine oturur. */
    public static float angle(double now) {
        double t = age(now);
        if (t < 0.0 || t > 22.0) {
            return 0.0F;
        }
        if (t < 3.0) {
            return (float) (22.0 * easeOut(t / 3.0));
        }
        if (t < 5.5) {
            double k = (t - 3.0) / 2.5;
            return (float) (22.0 + (-40.0 - 22.0) * k * k);
        }
        return (float) (-40.0 * Math.exp(-(t - 5.5) * 0.42));
    }

    /** Enerji yogunlugu 0..1 (halka genislemesi, kristal parlamasi). */
    public static float flare(double now) {
        double t = age(now);
        if (t < 0.0) {
            return 0.0F;
        }
        if (t < 3.0) {
            return (float) (t / 3.0 * 0.6);
        }
        if (t < 6.5) {
            return 1.0F;
        }
        return (float) Math.exp(-(t - 6.5) * 0.35);
    }

    /** Savrulma sirasinda kendi ekseni etrafinda tam donus (derece). */
    public static float roll(double now) {
        double t = age(now);
        if (t < 3.0 || t > 7.0) {
            return 0.0F;
        }
        double k = (t - 3.0) / 4.0;
        return (float) (360.0 * k * k * (3.0 - 2.0 * k));
    }

    /** Kamera tepmesi icin kisa tepe (savrulma ani). */
    public static float slashK(double now) {
        double t = age(now);
        if (t < 3.0 || t > 7.0) {
            return 0.0F;
        }
        return (float) Math.sin((t - 3.0) / 4.0 * Math.PI);
    }

    private static double easeOut(double x) {
        double c = Math.max(0.0, Math.min(1.0, x));
        return 1.0 - (1.0 - c) * (1.0 - c);
    }
}
