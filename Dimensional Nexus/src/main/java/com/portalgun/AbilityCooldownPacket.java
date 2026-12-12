package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Sunucu -> istemci: bir yetenegin gercek bekleme suresi (bitis tiki + toplam). HUD bunu gosterir. */
public class AbilityCooldownPacket {
    private final int slot;
    private final long endTick;
    private final int totalTicks;

    public AbilityCooldownPacket(int slot, long endTick, int totalTicks) {
        this.slot = slot;
        this.endTick = endTick;
        this.totalTicks = totalTicks;
    }

    public static void encode(AbilityCooldownPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.slot);
        buf.writeLong(msg.endTick);
        buf.writeVarInt(msg.totalTicks);
    }

    public static AbilityCooldownPacket decode(FriendlyByteBuf buf) {
        return new AbilityCooldownPacket(buf.readByte(), buf.readLong(), buf.readVarInt());
    }

    public static void handle(AbilityCooldownPacket msg, Supplier<NetworkEvent.Context> ctx) {
        // HudState duz alanlardan olusur; istemci siniflarina dokunmaz
        ctx.get().enqueueWork(() -> HudState.setCooldown(msg.slot, msg.endTick, msg.totalTicks));
        ctx.get().setPacketHandled(true);
    }
}
