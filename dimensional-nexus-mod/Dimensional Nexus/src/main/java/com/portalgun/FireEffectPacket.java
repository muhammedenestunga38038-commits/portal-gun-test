package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Bir oyuncu ateş edince yakindaki istemcilere haber verir (3. sahis geri tepme animasyonu icin). */
public class FireEffectPacket {
    private final int entityId;

    public FireEffectPacket(int entityId) {
        this.entityId = entityId;
    }

    public static void encode(FireEffectPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
    }

    public static FireEffectPacket decode(FriendlyByteBuf buf) {
        return new FireEffectPacket(buf.readVarInt());
    }

    public static void handle(FireEffectPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFireHandler.onFire(msg.entityId)));
        ctx.get().setPacketHandled(true);
    }
}
