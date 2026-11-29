package com.portalgun;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

/** Istemcide Overdrive tusuna basilinca sunucuda elindeki silahin modunu degistirir. */
public class ToggleOverdrivePacket {
    public ToggleOverdrivePacket() {
    }

    public static void encode(ToggleOverdrivePacket msg, FriendlyByteBuf buf) {
    }

    public static ToggleOverdrivePacket decode(FriendlyByteBuf buf) {
        return new ToggleOverdrivePacket();
    }

    public static void handle(ToggleOverdrivePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) {
                return;
            }
            ItemStack gun = PortalGunItem.heldGun(player);
            if (gun.isEmpty()) {
                return;
            }
            boolean now = !PortalGunItem.isOverdrive(gun);
            gun.getOrCreateTag().putBoolean(PortalGunItem.TAG_OVERDRIVE, now);
            player.level().playSound(null, player.blockPosition(),
                    now ? ModSounds.OVERDRIVE_ON.get() : ModSounds.OVERDRIVE_OFF.get(),
                    SoundSource.PLAYERS, 0.9F, 1.0F);
            player.displayClientMessage(
                    Component.translatable(now ? "message.portalgun.overdrive_on" : "message.portalgun.overdrive_off"),
                    true);
        });
        ctx.get().setPacketHandled(true);
    }
}
