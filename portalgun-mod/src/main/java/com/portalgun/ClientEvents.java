package com.portalgun;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEvents {
    /** Havaya sol tik. */
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (PortalGunItem.isHolding(event.getEntity())) {
            ModNetwork.CHANNEL.sendToServer(new ShootOrangePacket());
        }
    }

    /** Bloga sol tik: kazmayi iptal et, ikinci portali at. */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && PortalGunItem.isHolding(event.getEntity())) {
            event.setCanceled(true);
            ModNetwork.CHANNEL.sendToServer(new ShootOrangePacket());
        }
    }

    /** Silah elindeyken namlunun cevresinde mor enerji kivilcimlari. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player p = event.player;
        if (event.phase != TickEvent.Phase.END || !p.level().isClientSide()) {
            return;
        }
        if (!PortalGunItem.isHolding(p)) {
            return;
        }
        RandomSource rnd = p.getRandom();
        if (rnd.nextInt(3) != 0) {
            return;
        }
        Vec3 look = p.getViewVector(1.0F);
        Vec3 pos = p.getEyePosition().add(look.scale(0.9)).add(0.0, -0.35, 0.0);
        p.level().addParticle(ParticleTypes.WITCH,
                pos.x + (rnd.nextDouble() - 0.5) * 0.3,
                pos.y + (rnd.nextDouble() - 0.5) * 0.3,
                pos.z + (rnd.nextDouble() - 0.5) * 0.3,
                0.0, 0.01, 0.0);
    }
}
