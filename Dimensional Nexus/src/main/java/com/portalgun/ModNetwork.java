package com.portalgun;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL = "4";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PortalGunMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void register() {
        CHANNEL.registerMessage(0, ShootOrangePacket.class,
                ShootOrangePacket::encode, ShootOrangePacket::decode, ShootOrangePacket::handle);
        CHANNEL.registerMessage(1, ToggleOverdrivePacket.class,
                ToggleOverdrivePacket::encode, ToggleOverdrivePacket::decode, ToggleOverdrivePacket::handle);
        CHANNEL.registerMessage(2, ClosePortalsPacket.class,
                ClosePortalsPacket::encode, ClosePortalsPacket::decode, ClosePortalsPacket::handle);
        CHANNEL.registerMessage(3, FireEffectPacket.class,
                FireEffectPacket::encode, FireEffectPacket::decode, FireEffectPacket::handle);
        CHANNEL.registerMessage(4, PortalStatePacket.class,
                PortalStatePacket::encode, PortalStatePacket::decode, PortalStatePacket::handle);
    }
}
