package com.portalgun;

import java.util.HashMap;
import java.util.Map;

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

    // ================= Z - Nexus Slash animasyonu =================
    // Zaman cizgisi (tik): [0, W] enerji yukleme -> [W, W+2.5] savurma -> sonrasi sonumlu oturma.
    /** Tum oyuncularin yetenek baslangici (varlik no -> {oyun tiki, windup}); ucuncu sahis kol pozu icin. */
    private static final Map<Integer, double[]> ABILITY = new HashMap<>();
    public static long zLastStart = -1000L;
    public static int zWindup = 7;
    private static boolean zPending = false;
    private static double zStart = 0.0;

    public static void startAbility(int entityId, int slot, long gameTime, int windup) {
        if (slot != 0) {
            return;
        }
        ABILITY.put(entityId, new double[] {gameTime, windup});
    }

    /** Yerel oyuncunun Z animasyonunu baslatir (ilk cizim karesinden itibaren sifirdan oynar). */
    public static void startLocal(long gameTime, int windup) {
        zLastStart = gameTime;
        zWindup = windup;
        zPending = true;
    }

    /** Bu varlik yakinlarda bir yetenek (Z) baslatti mi? Sol tik efektinin yetenek savurmasina karismamasi icin. */
    public static boolean abilityActive(int entityId, double now) {
        double[] a = ABILITY.get(entityId);
        return a != null && now >= a[0] - 1.0 && now - a[0] < a[1] + 12.0;
    }

    public static void pruneAbilities(long now) {
        ABILITY.values().removeIf(a -> now - a[0] > 60.0);
    }

    /** 0..1: bu varligin enerji yukleme ilerlemesi; windup disinda -1. Ucuncu sahis kol pozu icin. */
    public static float windupProgress(int entityId, double now) {
        double[] a = ABILITY.get(entityId);
        if (a == null) {
            return -1.0F;
        }
        double t = now - a[0];
        if (t < 0.0 || t > a[1] + 0.5) {
            return -1.0F;
        }
        return (float) Math.min(1.0, t / Math.max(a[1], 1.0));
    }

    private static double zAge(double now) {
        if (zLastStart < 0L) {
            return -1.0;
        }
        if (zPending) {
            zPending = false;
            zStart = now;
        }
        return now - zStart;
    }

    /** Kilicin egilme acisi (derece): yuklenirken yukari kalkar + titrer, savrulurken hizla one iner, sonra oturur. */
    public static float zAngle(double now) {
        double t = zAge(now);
        double w = zWindup;
        if (t < 0.0 || t > w + 20.0) {
            return 0.0F;
        }
        if (t < w) {
            double k = t / w;
            return (float) (30.0 * (1.0 - (1.0 - k) * (1.0 - k)) + Math.sin(t * 2.6) * 1.4 * k);
        }
        double u = t - w;
        if (u < 2.5) {
            double k = u / 2.5;
            return (float) (30.0 + (-62.0 - 30.0) * k * k);
        }
        return (float) (-62.0 * Math.exp(-(u - 2.5) * 0.38));
    }

    /** Enerji yogunlugu 0..1: yuklenirken artar, savurma aninda tepe, sonra azalir. */
    public static float zEnergy(double now) {
        double t = zAge(now);
        double w = zWindup;
        if (t < 0.0) {
            return 0.0F;
        }
        if (t < w) {
            double k = t / w;
            return (float) (k * k);
        }
        double u = t - w;
        return u < 2.5 ? 1.0F : (float) Math.exp(-(u - 2.5) * 0.5);
    }

    /** Yuklenme ilerlemesi 0..1 (halkalar daralir ve hizlanir). */
    public static float zGather(double now) {
        double t = zAge(now);
        double w = zWindup;
        if (t < 0.0 || t > w) {
            return 0.0F;
        }
        return (float) (t / w);
    }

    /** Savurma isigi: kesigin cikis aninda parlama. */
    public static float zFlash(double now) {
        double t = zAge(now);
        double u = t - zWindup;
        if (t < 0.0 || u < 0.0) {
            return 0.0F;
        }
        return (float) (u < 0.6 ? u / 0.6 : Math.exp(-(u - 0.6) * 0.7));
    }

    /** Savurma izi (yay) gorunurlugu 0..1: savurma ani tepe, ~10 tik. */
    public static float zTrail(double now) {
        double u = zAge(now) - zWindup;
        if (u < 0.0 || u > 10.0) {
            return 0.0F;
        }
        return (float) Math.sin(Math.min(1.0, u / 10.0) * Math.PI);
    }

    /** Savurma sirasinda kendi ekseni etrafinda donus (derece). */
    public static float zRoll(double now) {
        double u = zAge(now) - zWindup;
        if (u < 0.0 || u > 3.5) {
            return 0.0F;
        }
        double k = u / 3.5;
        return (float) (360.0 * k * k * (3.0 - 2.0 * k));
    }

    /** Kamera tepmesi (savurma ani). */
    public static float zKick(double now) {
        double u = zAge(now) - zWindup;
        if (u < 0.0 || u > 4.0) {
            return 0.0F;
        }
        return (float) Math.sin(u / 4.0 * Math.PI);
    }

    /** Tik tabanli parlama (halka hizi icin). */
    public static float zFlareTick(long now) {
        double t = now - zLastStart;
        double w = zWindup;
        if (t < 0.0 || t > w + 14.0) {
            return 0.0F;
        }
        return t < w ? (float) (0.4 + 0.6 * t / w) : (float) Math.exp(-(t - w) * 0.25);
    }
}
