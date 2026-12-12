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
    // Z - Nexus Slash (Boyutsal Kesik)
    public static final ForgeConfigSpec.DoubleValue SLASH_DAMAGE;
    public static final ForgeConfigSpec.IntValue SLASH_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue SLASH_WINDUP_TICKS;
    public static final ForgeConfigSpec.DoubleValue SLASH_RANGE;
    public static final ForgeConfigSpec.DoubleValue SLASH_WIDTH;
    public static final ForgeConfigSpec.DoubleValue SLASH_KNOCKBACK;
    public static final ForgeConfigSpec.DoubleValue SLASH_IMPACT_RADIUS;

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
        b.push("nexus_slash");
        SLASH_DAMAGE = b.comment("Z - Nexus Slash hasari (normal saldiridan bagimsiz; 2.0 = 1 kalp).")
                .defineInRange("slashDamage", 18.0, 0.0, 1000.0);
        SLASH_COOLDOWN_TICKS = b.comment("Nexus Slash bekleme suresi (tik; 20 tik = 1 saniye). HUD bu sureyi gosterir.")
                .defineInRange("slashCooldownTicks", 240, 0, 72000);
        SLASH_WINDUP_TICKS = b.comment("Enerji yuklenme suresi (tik); animasyon ve kesigin firlama ani bu sureyle senkronlu.")
                .defineInRange("slashWindupTicks", 7, 1, 40);
        SLASH_RANGE = b.comment("Kesigin gidebildigi en uzun mesafe (blok).")
                .defineInRange("slashRange", 24.0, 2.0, 96.0);
        SLASH_WIDTH = b.comment("Kesigin yatay genisligi (blok).")
                .defineInRange("slashWidth", 6.0, 0.5, 20.0);
        SLASH_KNOCKBACK = b.comment("Kesigin itme gucu.")
                .defineInRange("slashKnockback", 1.2, 0.0, 5.0);
        SLASH_IMPACT_RADIUS = b.comment("Carpisma noktasindaki patlamanin yaricapi (blok); patlama hasari slashDamage'in %60'idir.")
                .defineInRange("slashImpactRadius", 3.5, 0.5, 12.0);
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

    public static double slashDamage() {
        try {
            return SLASH_DAMAGE.get();
        } catch (IllegalStateException e) {
            return 18.0;
        }
    }

    public static int slashCooldownTicks() {
        try {
            return SLASH_COOLDOWN_TICKS.get();
        } catch (IllegalStateException e) {
            return 240;
        }
    }

    public static int slashWindupTicks() {
        try {
            return SLASH_WINDUP_TICKS.get();
        } catch (IllegalStateException e) {
            return 7;
        }
    }

    public static double slashRange() {
        try {
            return SLASH_RANGE.get();
        } catch (IllegalStateException e) {
            return 24.0;
        }
    }

    public static double slashWidth() {
        try {
            return SLASH_WIDTH.get();
        } catch (IllegalStateException e) {
            return 6.0;
        }
    }

    public static double slashKnockback() {
        try {
            return SLASH_KNOCKBACK.get();
        } catch (IllegalStateException e) {
            return 1.2;
        }
    }

    public static double slashImpactRadius() {
        try {
            return SLASH_IMPACT_RADIUS.get();
        } catch (IllegalStateException e) {
            return 3.5;
        }
    }
}
