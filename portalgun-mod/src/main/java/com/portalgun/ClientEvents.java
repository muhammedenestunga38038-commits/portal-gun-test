package com.portalgun;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEvents {

    /** Ikinci (pembe) portali atar: animasyonu baslatir ve sunucuya paket yollar. */
    private static void fireSecondary(Player player) {
        ItemStack gun = PortalGunItem.heldGun(player);
        if (gun.isEmpty() || player.getCooldowns().isOnCooldown(gun.getItem())) {
            return;
        }
        GunState.fired(player.level().getGameTime(), PortalEntity.ORANGE);
        ModNetwork.CHANNEL.sendToServer(new ShootOrangePacket());
    }

    /** Havaya sol tik. */
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (PortalGunItem.isHolding(event.getEntity())) {
            fireSecondary(event.getEntity());
        }
    }

    /** Bloga sol tik: kazmayi iptal et, ikinci portali at. */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && PortalGunItem.isHolding(event.getEntity())) {
            event.setCanceled(true);
            fireSecondary(event.getEntity());
        }
    }

    /** Halka donus hizi, Overdrive tusu ve aktif portal taramasi. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack held = PortalGunItem.heldGun(mc.player);
        boolean holding = !held.isEmpty();
        boolean overdrive = holding && PortalGunItem.isOverdrive(held);
        long now = mc.level.getGameTime();

        double target = (overdrive ? 14.0 : 5.0) + GunState.fireK(now) * 40.0;
        GunState.ringSpeed += (target - GunState.ringSpeed) * 0.25;
        GunState.ringAngle += GunState.ringSpeed;

        while (KeyBindings.OVERDRIVE.consumeClick()) {
            if (holding) {
                ModNetwork.CHANNEL.sendToServer(new ToggleOverdrivePacket());
            }
        }

        if (holding && now % 10 == 0) {
            UUID id = mc.player.getUUID();
            boolean violet = false;
            boolean pink = false;
            for (PortalEntity p : mc.level.getEntitiesOfClass(PortalEntity.class,
                    mc.player.getBoundingBox().inflate(200.0), q -> id.equals(q.getSyncedOwner()))) {
                if (p.getColor() == PortalEntity.BLUE) {
                    violet = true;
                } else {
                    pink = true;
                }
            }
            GunState.violetActive = violet;
            GunState.pinkActive = pink;
        }
    }

    /** Silah elindeyken namlunun cevresinde mor enerji kivilcimlari (Overdrive'da daha yogun). */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player p = event.player;
        if (event.phase != TickEvent.Phase.END || !p.level().isClientSide()) {
            return;
        }
        ItemStack gun = PortalGunItem.heldGun(p);
        if (gun.isEmpty()) {
            return;
        }
        boolean overdrive = PortalGunItem.isOverdrive(gun);
        RandomSource rnd = p.getRandom();
        if (rnd.nextInt(overdrive ? 1 : 3) != 0) {
            return;
        }
        Vec3 look = p.getViewVector(1.0F);
        Vec3 pos = p.getEyePosition().add(look.scale(0.9)).add(0.0, -0.35, 0.0);
        double x = pos.x + (rnd.nextDouble() - 0.5) * 0.3;
        double y = pos.y + (rnd.nextDouble() - 0.5) * 0.3;
        double z = pos.z + (rnd.nextDouble() - 0.5) * 0.3;
        p.level().addParticle(ParticleTypes.WITCH, x, y, z, 0.0, 0.01, 0.0);
        if (overdrive) {
            p.level().addParticle(ParticleTypes.REVERSE_PORTAL, x, y, z, look.x * 0.05, 0.02, look.z * 0.05);
        }
    }
}
