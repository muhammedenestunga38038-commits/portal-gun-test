package com.portalgun;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/**
 * Boyutsal Kalkan (Nexus Sword, Shift + sag tik basili tutma). Sag tik dalgasi degismedi; kalkan yalnizca egilirken
 * baslar.
 *
 * Durum, oyunun kendi "esya kullanma" durumundan turetilir: sunucuda yetkili, tum istemcilerde ayni sekilde senkron
 * (yeni paket gerekmez). Hasar azaltma yalnizca sunucuda LivingHurtEvent ile yapilir; boylece cok oyunculuda dogru calisir.
 *
 *  - Olusma (ilk FORM_TICKS tik): kismi koruma (shieldFormingReduction) tam korumaya (shieldReduction) dogru yukselir.
 *  - Acik: tam koruma. Arkadan gelen hasarda koruma yariya duser (kalkan onde durur).
 *  - Kapanma (CLOSE_TICKS tik): yeniden kismi koruma.
 * Kapaninca (hangi yolla olursa olsun; bkz. onPlayerTick) esyanin ortak sag tik bekleme suresi baslar (shieldCooldownTicks); bekleme istemcide de senkron oldugundan
 * kalkan beklemedeyken hic baslamaz.
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NexusShield {
    public static final int FORM_TICKS = 10;
    public static final int CLOSE_TICKS = 8;

    /** Kapanma korumasinin bitecegi oyun tiki (sunucu). */
    private static final Map<UUID, Long> CLOSING = new HashMap<>();
    /** Kalkani acik olan oyuncular ve acildiklari tik (sunucu). */
    private static final Map<UUID, Long> RAISED = new HashMap<>();

    private NexusShield() {
    }

    /** Kalkan kaldirilmis mi (olusuyor ya da acik)? Kilic kullanim durumundan; her iki tarafta ayni sonucu verir. */
    public static boolean isRaised(LivingEntity entity) {
        return entity.isUsingItem() && entity.getUseItem().getItem() instanceof NexusSwordItem;
    }

    /** Su an gecerli hasar azaltma orani (0 = koruma yok). */
    public static float reduction(LivingEntity entity, long now) {
        double part = NexusConfig.shieldFormingReduction();
        if (isRaised(entity)) {
            double full = NexusConfig.shieldReduction();
            int t = entity.getTicksUsingItem();
            if (t >= FORM_TICKS) {
                return (float) full;
            }
            float k = Mth.clamp(t / (float) FORM_TICKS, 0.0F, 1.0F);
            k = k * k * (3.0F - 2.0F * k);
            return (float) (part + (full - part) * k);
        }
        Long end = CLOSING.get(entity.getUUID());
        return end != null && now < end ? (float) part : 0.0F;
    }

    /** Kalkan kaldirildi (sunucu): olusma sesi. */
    public static void onStart(ServerLevel level, Player player) {
        CLOSING.remove(player.getUUID());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NEXUS_SHIELD_FORM.get(),
                SoundSource.PLAYERS, 0.9F, 0.97F + level.random.nextFloat() * 0.06F);
    }

    /**
     * Her sunucu tikinde kalkan acik -> kapali gecisini yakalar. Kapanma TEK yoldan islenir: sag tik birakma, sure bitisi,
     * slot degistirme, esya birakma... hepsinde ayni bekleme suresi ve kapanma sesi (bekleme atlatilamaz).
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();
        boolean raised = isRaised(player);
        Long since = RAISED.get(player.getUUID());
        if (raised && since == null) {
            RAISED.put(player.getUUID(), now);
        } else if (!raised && since != null) {
            RAISED.remove(player.getUUID());
            close(player, (int) (now - since));
        }
    }

    /** Kalkan kapandi: bekleme suresi (cok kisa tutuslarda kisalir), kapanma korumasi ve sesi. */
    private static void close(ServerPlayer player, int usedTicks) {
        int cd = (int) (NexusConfig.shieldCooldownTicks() * Math.min(1.0, Math.max(0.2, usedTicks / 40.0)));
        if (cd > 0) {
            player.getCooldowns().addCooldown(PortalGunMod.NEXUS_SWORD.get(), cd);
        }
        Level level = player.level();
        CLOSING.put(player.getUUID(), level.getGameTime() + CLOSE_TICKS);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NEXUS_SHIELD_CLOSE.get(),
                SoundSource.PLAYERS, 0.8F, 0.97F + level.random.nextFloat() * 0.06F);
    }

    /** Hasar azaltma (yalnizca sunucuda calisir; olusma, acik ve kapanma evrelerinde). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(victim instanceof Player)) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return; // bosluk ve /kill gibi her seyi asan hasar
        }
        float r = reduction(victim, victim.level().getGameTime());
        if (r <= 0.0F) {
            return;
        }
        Vec3 from = source.getSourcePosition();
        if (from != null) {
            Vec3 look = victim.getLookAngle();
            Vec3 to = from.subtract(victim.position());
            double len = Math.sqrt(to.x * to.x + to.z * to.z);
            double flat = Math.sqrt(look.x * look.x + look.z * look.z);
            if (len > 1.0E-4 && flat > 1.0E-4 && (look.x * to.x + look.z * to.z) / (len * flat) < -0.15) {
                r *= 0.5F; // saldiri arkadan: kalkan onde oldugu icin koruma yarim
            }
        }
        event.setAmount(event.getAmount() * (1.0F - r));
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.NEXUS_SHIELD_HIT.get(),
                SoundSource.PLAYERS, 0.9F, 0.92F + victim.level().random.nextFloat() * 0.16F);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CLOSING.remove(event.getEntity().getUUID());
        RAISED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CLOSING.clear();
        RAISED.clear();
    }
}
