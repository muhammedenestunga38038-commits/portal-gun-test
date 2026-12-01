package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Istemcide sol tik yapilinca sunucuya "turuncu portal at" der. */
public class ShootOrangePacket {
    public ShootOrangePacket() {
    }

    public static void encode(ShootOrangePacket msg, FriendlyByteBuf buf) {
    }

    public static ShootOrangePacket decode(FriendlyByteBuf buf) {
        return new ShootOrangePacket();
    }

    public static void handle(ShootOrangePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                PortalGunItem.shoot(player, PortalEntity.ORANGE);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
