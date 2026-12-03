package com.portalgun;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Sunucu tarafi portal kaydi (oyuncu -> yuklu portallari). Portal eklenince/kalkinca sahibine otomatik durum
 * paketi gider; boylece panel, istemci tarafi tahmin yerine hep sunucudaki gercek duruma bakar.
 * Yalnizca sunucu iş parcaciginda kullanilir.
 */
public final class PortalRegistry {
    private static final Map<UUID, Set<PortalEntity>> BY_OWNER = new HashMap<>();

    private PortalRegistry() {
    }

    public static void add(PortalEntity portal) {
        if (portal.getOwner() == null) {
            return;
        }
        BY_OWNER.computeIfAbsent(portal.getOwner(), k -> new HashSet<>()).add(portal);
        sync(portal);
    }

    public static void remove(PortalEntity portal) {
        UUID owner = portal.getOwner();
        if (owner == null) {
            return;
        }
        Set<PortalEntity> set = BY_OWNER.get(owner);
        if (set != null) {
            set.remove(portal);
            if (set.isEmpty()) {
                BY_OWNER.remove(owner);
            }
        }
        sync(portal);
    }

    public static boolean has(UUID owner, int color) {
        Set<PortalEntity> set = BY_OWNER.get(owner);
        if (set == null) {
            return false;
        }
        for (PortalEntity p : set) {
            if (!p.isRemoved() && !p.isClosing() && p.getColor() == color) {
                return true;
            }
        }
        return false;
    }

    public static int count(UUID owner) {
        return (has(owner, PortalEntity.BLUE) ? 1 : 0) + (has(owner, PortalEntity.ORANGE) ? 1 : 0);
    }

    /** Portal durumu degisti (ornegin kapanis basladi): sahibine guncel durumu gonder. */
    public static void refresh(PortalEntity portal) {
        sync(portal);
    }

    /** Oyuncuya portallarinin guncel durumunu gonderir. */
    public static void sendState(ServerPlayer player) {
        UUID id = player.getUUID();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new PortalStatePacket(has(id, PortalEntity.BLUE), has(id, PortalEntity.ORANGE)));
    }

    private static void sync(PortalEntity portal) {
        MinecraftServer server = portal.level().getServer();
        if (server == null) {
            return;
        }
        ServerPlayer owner = server.getPlayerList().getPlayer(portal.getOwner());
        if (owner != null) {
            sendState(owner);
        }
    }

    public static void clear() {
        BY_OWNER.clear();
    }
}
