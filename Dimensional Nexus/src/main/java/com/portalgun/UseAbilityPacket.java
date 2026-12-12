package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Istemci -> sunucu: oyuncu bir yetenek tusuna bastı (0 = Z, 1 = C, 2 = X, 3 = V). Karar sunucuda verilir. */
public class UseAbilityPacket {
    private final int slot;

    public UseAbilityPacket(int slot) {
        this.slot = slot;
    }

    public static void encode(UseAbilityPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.slot);
    }

    public static UseAbilityPacket decode(FriendlyByteBuf buf) {
        return new UseAbilityPacket(buf.readByte());
    }

    public static void handle(UseAbilityPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && msg.slot >= 0 && msg.slot < HudState.SLOTS) {
                NexusAbilities.request(player, msg.slot);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
