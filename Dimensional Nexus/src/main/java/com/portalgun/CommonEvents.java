package com.portalgun;

import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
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

    /** Oyuncu girince portal durumunu (sunucudaki gercek durum) istemciye gonder. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PortalRegistry.sendState(sp);
        }
    }

    /** Dunya kapaninca kayit temizlenir (tek oyunculu dunyalar arasi eski portal referansi kalmasin). */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PortalRegistry.clear();
    }

    /** Silah uretilince (crafting) "Nexus Online" basarimini verir. */
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        boolean gun = event.getCrafting().getItem() instanceof PortalGunItem;
        boolean sword = event.getCrafting().getItem() instanceof NexusSwordItem;
        if ((!gun && !sword)
                || !(event.getEntity() instanceof ServerPlayer player)
                || player.getServer() == null) {
            return;
        }
        Advancement adv = player.getServer().getAdvancements()
                .getAdvancement(new ResourceLocation(PortalGunMod.MODID, gun ? "craft_nexus_blaster" : "craft_nexus_sword"));
        if (adv != null) {
            player.getAdvancements().award(adv, "crafted");
        }
    }
}
