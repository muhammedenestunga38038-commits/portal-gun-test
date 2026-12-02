package com.portalgun;

import net.minecraft.client.Minecraft;

/** Yalnizca istemcide yuklenir. */
public class ClientFireHandler {
    public static void onFire(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            GunState.markFired(entityId, mc.level.getGameTime());
        }
    }
}
