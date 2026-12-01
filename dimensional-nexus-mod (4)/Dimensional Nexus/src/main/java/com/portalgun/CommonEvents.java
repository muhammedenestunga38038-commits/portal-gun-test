package com.portalgun;

import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CommonEvents {
    /** Portal silahiyla bir varliga sol tiklayinca saldirmasin, turuncu portal atsin. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (PortalGunItem.isHolding(player)) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer sp) {
                PortalGunItem.shoot(sp, PortalEntity.ORANGE);
            }
        }
    }

    /** Silah uretilince (crafting) "Nexus Online" basarimini verir. */
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getCrafting().getItem() instanceof PortalGunItem)
                || !(event.getEntity() instanceof ServerPlayer player)
                || player.getServer() == null) {
            return;
        }
        Advancement adv = player.getServer().getAdvancements()
                .getAdvancement(new ResourceLocation(PortalGunMod.MODID, "craft_nexus_blaster"));
        if (adv != null) {
            player.getAdvancements().award(adv, "crafted");
        }
    }
}
