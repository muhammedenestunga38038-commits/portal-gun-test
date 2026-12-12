package com.portalgun;

import net.minecraft.client.Minecraft;

/** Yalnizca istemcide yuklenir. */
public class ClientAbilityHandler {
    public static void onStart(int entityId, int slot, int windupTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        SwordState.startAbility(entityId, slot, now, windupTicks);
        if (mc.player != null && mc.player.getId() == entityId) {
            HudState.activate(slot, now); // ust orta afis + sol alt bildirim
            SwordState.startLocal(now, windupTicks);
        }
    }
}
