package com.portalgun;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

    /** Halka donus hizi, tuslar (Overdrive / Portallari Kapat) ve aktif portal taramasi. */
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
        while (KeyBindings.CLOSE_PORTALS.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ClosePortalsPacket());
            GunState.violetActive = false;
            GunState.pinkActive = false;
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
}
