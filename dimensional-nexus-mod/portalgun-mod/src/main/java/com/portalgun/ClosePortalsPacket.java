package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.NetworkEvent;

/** Istemcide "Portallari Kapat" tusuna basilinca sunucuda oyuncuya ait butun portallari kaldirir. */
public class ClosePortalsPacket {
    public ClosePortalsPacket() {
    }

    public static void encode(ClosePortalsPacket msg, FriendlyByteBuf buf) {
    }

    public static ClosePortalsPacket decode(FriendlyByteBuf buf) {
        return new ClosePortalsPacket();
    }

    public static void handle(ClosePortalsPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.getServer() == null) {
                return;
            }
            int closed = PortalEntity.closeAll(player.getServer(), player.getUUID());
            if (closed > 0) {
                player.level().playSound(null, player.blockPosition(), ModSounds.OVERDRIVE_OFF.get(),
                        SoundSource.PLAYERS, 0.8F, 1.4F);
                player.displayClientMessage(Component.translatable("message.portalgun.portals_closed", closed), true);
            } else {
                player.displayClientMessage(Component.translatable("message.portalgun.no_portals"), true);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
