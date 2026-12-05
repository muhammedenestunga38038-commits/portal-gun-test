package com.portalgun;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Nexus Sword ayarlari. Dosya: config/dimensional-nexus-common.toml (oyun/sunucu kapaliyken duzenle ya da
 * Forge'un config menusunden degistir). Kilicin yakin dovus hasari NexusTier.java icindedir.
 */
public final class NexusConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue WAVE_DAMAGE;
    public static final ForgeConfigSpec.IntValue WAVE_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue WAVE_RANGE;
    public static final ForgeConfigSpec.DoubleValue WAVE_WIDTH;
    public static final ForgeConfigSpec.DoubleValue WAVE_KNOCKBACK;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("nexus_sword");
        WAVE_DAMAGE = b.comment("Nexus Dalgasi (sag tik) hasari (can puani; 2.0 = 1 kalp).")
                .defineInRange("waveDamage", 14.0, 0.0, 1000.0);
        WAVE_COOLDOWN_TICKS = b.comment("Nexus Dalgasi bekleme suresi (tik; 20 tik = 1 saniye).")
                .defineInRange("waveCooldownTicks", 200, 0, 72000);
        WAVE_RANGE = b.comment("Dalganin gidebildigi en uzun mesafe (blok).")
                .defineInRange("waveRange", 16.0, 2.0, 64.0);
        WAVE_WIDTH = b.comment("Dalganin yatay genisligi (blok); bu genislikteki dusmanlara vurur.")
                .defineInRange("waveWidth", 3.2, 0.5, 12.0);
        WAVE_KNOCKBACK = b.comment("Dalganin itme gucu.")
                .defineInRange("waveKnockback", 0.9, 0.0, 5.0);
        b.pop();
        SPEC = b.build();
    }

    private NexusConfig() {
    }

    // Ayarlar yuklenmeden okunursa (ornegin erken tooltip) varsayilan degerler doner
    public static double waveDamage() {
        try {
            return WAVE_DAMAGE.get();
        } catch (IllegalStateException e) {
            return 14.0;
        }
    }

    public static int waveCooldownTicks() {
        try {
            return WAVE_COOLDOWN_TICKS.get();
        } catch (IllegalStateException e) {
            return 200;
        }
    }

    public static double waveRange() {
        try {
            return WAVE_RANGE.get();
        } catch (IllegalStateException e) {
            return 16.0;
        }
    }

    public static double waveWidth() {
        try {
            return WAVE_WIDTH.get();
        } catch (IllegalStateException e) {
            return 3.2;
        }
    }

    public static double waveKnockback() {
        try {
            return WAVE_KNOCKBACK.get();
        } catch (IllegalStateException e) {
            return 0.9;
        }
    }
}
