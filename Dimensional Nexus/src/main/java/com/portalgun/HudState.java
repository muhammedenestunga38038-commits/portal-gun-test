package com.portalgun;

/** Nexus Sword HUD durumu: yetenek bekleme sureleri (sunucudan gelir) ve bildirim zamanlari. Yalnizca istemcide okunur. */
public final class HudState {
    private HudState() {
    }

    public static final int SLOTS = 4;
    /** Sunucu oyun tiki cinsinden bekleme bitis zamani ve toplam sure (HUD gercek sureyi gosterir). */
    public static final long[] cdEnd = new long[SLOTS];
    public static final int[] cdTotal = new int[] {1, 1, 1, 1};

    public static long bannerStart = -10000L;
    public static long toastStart = -10000L;
    public static int bannerSlot = 0;

    public static void setCooldown(int slot, long end, int total) {
        if (slot >= 0 && slot < SLOTS) {
            cdEnd[slot] = end;
            cdTotal[slot] = Math.max(total, 1);
        }
    }

    /** Kalan sure (tik, kesirli). 0 = hazir. */
    public static double remaining(int slot, double now) {
        if (slot < 0 || slot >= SLOTS) {
            return 0.0;
        }
        return Math.max(0.0, cdEnd[slot] - now);
    }

    public static void activate(int slot, long gameTime) {
        bannerSlot = slot;
        bannerStart = gameTime;
        toastStart = gameTime;
    }

    public static void reset() {
        for (int i = 0; i < SLOTS; i++) {
            cdEnd[i] = 0L;
            cdTotal[i] = 1;
        }
        bannerStart = -10000L;
        toastStart = -10000L;
    }
}
