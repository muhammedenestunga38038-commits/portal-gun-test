package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Sunucu -> istemci: oyuncunun mor / pembe portalinin acik olup olmadigi. */
public class PortalStatePacket {
    private final boolean violet;
    private final boolean pink;

    public PortalStatePacket(boolean violet, boolean pink) {
        this.violet = violet;
        this.pink = pink;
    }

    public static void encode(PortalStatePacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.violet);
        buf.writeBoolean(msg.pink);
    }

    public static PortalStatePacket decode(FriendlyByteBuf buf) {
        return new PortalStatePacket(buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(PortalStatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        // GunState yalnizca duz alanlar icerir; istemci siniflarina dokunmaz
        ctx.get().enqueueWork(() -> {
            int before = GunState.activeCount();
            GunState.violetActive = msg.violet;
            GunState.pinkActive = msg.pink;
            if (GunState.activeCount() > before) {
                GunState.stateChangeMs = System.currentTimeMillis(); // panelde kisa parlama
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
