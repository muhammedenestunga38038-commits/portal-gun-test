package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.settings.IKeyConflictContext;

/**
 * Nexus Sword yetenek tuslari yalnizca kilic elde tutulurken etkindir. Boylece Z/C/X/V, baska tuslarla
 * (ornegin Nexus Blaster'in V tusu) kontrol menusunde carpisma olarak gorunmez.
 */
public class NexusKeyContext implements IKeyConflictContext {
    @Override
    public boolean isActive() {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen == null && mc.player != null && mc.player.getMainHandItem().getItem() instanceof NexusSwordItem;
    }

    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return other == this;
    }
}
