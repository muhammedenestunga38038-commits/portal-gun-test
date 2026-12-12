package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Sunucu -> istemci: bir oyuncu yetenegini baslatti (yukleme animasyonu, HUD bildirimi). */
public class AbilityStartPacket {
    private final int entityId;
    private final int slot;
    private final int windupTicks;

    public AbilityStartPacket(int entityId, int slot, int windupTicks) {
        this.entityId = entityId;
        this.slot = slot;
        this.windupTicks = windupTicks;
    }

    public static void encode(AbilityStartPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeByte(msg.slot);
        buf.writeByte(msg.windupTicks);
    }

    public static AbilityStartPacket decode(FriendlyByteBuf buf) {
        return new AbilityStartPacket(buf.readVarInt(), buf.readByte(), buf.readByte());
    }

    public static void handle(AbilityStartPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientAbilityHandler.onStart(msg.entityId, msg.slot, msg.windupTicks)));
        ctx.get().setPacketHandled(true);
    }
}
