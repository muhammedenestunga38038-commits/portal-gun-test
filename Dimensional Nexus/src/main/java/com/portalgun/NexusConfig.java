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
    // Sol tik kombosu - 3. saldiri: Energy Ring'in hedefi arayan kristal parcalari
    public static final ForgeConfigSpec.IntValue RING_SHARD_COUNT;
    public static final ForgeConfigSpec.DoubleValue RING_TOTAL_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue RING_SEEK_RADIUS;
    public static final ForgeConfigSpec.IntValue RING_COOLDOWN_TICKS;
    // Sag tik savunma yetenegi: Boyutsal Kalkan (Shift + sag tik basili tutma)
    public static final ForgeConfigSpec.DoubleValue SHIELD_REDUCTION;
    public static final ForgeConfigSpec.DoubleValue SHIELD_FORMING_REDUCTION;
    public static final ForgeConfigSpec.IntValue SHIELD_MAX_TICKS;
    public static final ForgeConfigSpec.IntValue SHIELD_COOLDOWN_TICKS;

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
                .defineInRange("slashCooldownTicks", 200, 0, 72000);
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
        b.push("nexus_ring");
        RING_SHARD_COUNT = b.comment("Energy Ring'den cikan hedefi arayan kristal parca sayisi.")
                .defineInRange("ringShardCount", 6, 1, 12);
        RING_TOTAL_DAMAGE = b.comment("Parcalarin TOPLAM hasari (parca sayisina bolunur; 2.0 = 1 kalp). Normal vurusa eklenir, hedefler arasinda paylasilir.")
                .defineInRange("ringTotalDamage", 6.0, 0.0, 1000.0);
        RING_SEEK_RADIUS = b.comment("Parcalarin dusman aradigi yaricap (blok), halkanin merkezinden olculur.")
                .defineInRange("ringSeekRadius", 8.0, 1.0, 24.0);
        RING_COOLDOWN_TICKS = b.comment("Iki Energy Ring hasari arasindaki en kisa sure (tik). Hizli tiklayarak hasar kasilmasini engeller.")
                .defineInRange("ringCooldownTicks", 30, 0, 400);
        b.pop();
        b.push("nexus_shield");
        SHIELD_REDUCTION = b.comment("Kalkan tamamen acikken onden gelen hasarin engellenen orani (0.6 = %60). Arkadan gelen hasarda yariya duser.")
                .defineInRange("shieldReduction", 0.6, 0.0, 0.95);
        SHIELD_FORMING_REDUCTION = b.comment("Kalkan olusurken ve kapanirken sagladigi kismi koruma orani.")
                .defineInRange("shieldFormingReduction", 0.25, 0.0, 0.95);
        SHIELD_MAX_TICKS = b.comment("Kalkanin en uzun acik kalma suresi (tik; 20 tik = 1 saniye). Sonunda kendiliginden kapanir.")
                .defineInRange("shieldMaxTicks", 120, 20, 1200);
        SHIELD_COOLDOWN_TICKS = b.comment("Kalkan kapandiktan sonraki bekleme suresi (tik). Esyanin ortak sag tik beklemesidir: Nexus Dalgasi da bu sure boyunca kullanilamaz.")
                .defineInRange("shieldCooldownTicks", 100, 0, 2400);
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
            return 200;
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

    public static int ringShardCount() {
        try {
            return RING_SHARD_COUNT.get();
        } catch (IllegalStateException e) {
            return 6;
        }
    }

    public static double ringTotalDamage() {
        try {
            return RING_TOTAL_DAMAGE.get();
        } catch (IllegalStateException e) {
            return 6.0;
        }
    }

    public static double ringSeekRadius() {
        try {
            return RING_SEEK_RADIUS.get();
        } catch (IllegalStateException e) {
            return 8.0;
        }
    }

    public static int ringCooldownTicks() {
        try {
            return RING_COOLDOWN_TICKS.get();
        } catch (IllegalStateException e) {
            return 30;
        }
    }

    public static double shieldReduction() {
        try {
            return SHIELD_REDUCTION.get();
        } catch (IllegalStateException e) {
            return 0.6;
        }
    }

    public static double shieldFormingReduction() {
        try {
            return SHIELD_FORMING_REDUCTION.get();
        } catch (IllegalStateException e) {
            return 0.25;
        }
    }

    public static int shieldMaxTicks() {
        try {
            return SHIELD_MAX_TICKS.get();
        } catch (IllegalStateException e) {
            return 120;
        }
    }

    public static int shieldCooldownTicks() {
        try {
            return SHIELD_COOLDOWN_TICKS.get();
        } catch (IllegalStateException e) {
            return 100;
        }
    }
}
