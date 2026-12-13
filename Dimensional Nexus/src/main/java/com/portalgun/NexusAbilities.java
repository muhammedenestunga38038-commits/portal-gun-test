package com.portalgun;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Nexus Sword yetenekleri (sunucu yetkili). Bekleme suresi, yukleme (windup) ve firlatma burada yonetilir;
 * istemci yalnizca istek yollar ve sunucudan gelen durumu gosterir.
 * Su an yalnizca slot 0 (Z - Nexus Slash) calisir; C, X, V sonraki guncellemeler icin ayrilmistir.
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NexusAbilities {
    public static final int SLOT_Z = 0;

    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();   // oyuncu -> {bitis, toplam} (yalnizca Z var)
    private static final Map<UUID, Long> PENDING = new HashMap<>();       // oyuncu -> firlatma tiki

    private NexusAbilities() {
    }

    /** Oyuncu bir yetenek tusuna basti. Tum kontroller burada. */
    public static void request(ServerPlayer player, int slot) {
        if (slot != SLOT_Z) {
            return; // C, X, V henuz kullanilamaz
        }
        if (!player.isAlive() || player.isSpectator() || !(player.getMainHandItem().getItem() instanceof NexusSwordItem)) {
            return;
        }
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        if (PENDING.containsKey(id)) {
            return; // zaten yukleniyor
        }
        long[] cd = COOLDOWNS.get(id);
        if (cd != null && now < cd[0]) {
            double left = (cd[0] - now) / 20.0;
            player.displayClientMessage(Component.translatable("message.portalgun.ability_cooldown",
                    Component.translatable("ability.portalgun.z.name"), String.format("%.1f", left)), true);
            return;
        }
        int windup = NexusConfig.slashWindupTicks();
        int total = NexusConfig.slashCooldownTicks();
        PENDING.put(id, now + windup);
        COOLDOWNS.put(id, new long[] {now + total, total});
        sendCooldown(player, now + total, total);

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NEXUS_SLASH_CHARGE.get(),
                SoundSource.PLAYERS, 0.9F, 1.0F);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new AbilityStartPacket(player.getId(), slot, windup));
    }

    private static void sendCooldown(ServerPlayer player, long end, int total) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new AbilityCooldownPacket(SLOT_Z, end, total));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();
        Long release = PENDING.get(id);
        if (release == null) {
            return;
        }
        long now = player.level().getGameTime();
        if (!player.isAlive() || !(player.getMainHandItem().getItem() instanceof NexusSwordItem)) {
            // Yukleme sirasinda kilic birakildi / oyuncu oldu: iptal, kisa bir bekleme kalir
            PENDING.remove(id);
            long end = now + 20;
            COOLDOWNS.put(id, new long[] {end, 20});
            sendCooldown(player, end, 20);
            return;
        }
        if (now >= release) {
            PENDING.remove(id);
            release(player);
        }
    }

    /** Yukleme bitti: oyuncu kilici savurur, boyutsal kesik firlar. */
    private static void release(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        player.getMainHandItem().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        NexusCombo.markAbility(player); // Z savurmasi sol tik kombosuna sayilmaz
        player.swing(InteractionHand.MAIN_HAND, true);
        NexusSlashEntity.cast(level, player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            long[] cd = COOLDOWNS.get(player.getUUID());
            if (cd != null && player.level().getGameTime() < cd[0]) {
                sendCooldown(player, cd[0], (int) cd[1]);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COOLDOWNS.clear();
        PENDING.clear();
    }
}
