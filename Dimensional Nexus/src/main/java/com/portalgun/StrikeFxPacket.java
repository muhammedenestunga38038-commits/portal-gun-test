package com.portalgun;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Sunucu -> istemci: bir oyuncunun sol tik kombosundaki kesis efekti.
 * type: 0 Circular Slash, 1 Cross Slash, 2 Energy Ring. Ring icin hedefi arayan parcalarin plani da gelir;
 * parcalarin hasari sunucuda ayni plana gore (ayni tikte) uygulanir, istemci yalnizca gosterir.
 */
public class StrikeFxPacket {
    /** Hedefi arayan tek bir kristal parca. targetId -1: hedef yok (parca yalnizca dagilip kaybolur). */
    public static final class Shard {
        public final int targetId;
        public final int delay;
        public final int flight;
        public final float tx;
        public final float ty;
        public final float tz;

        public Shard(int targetId, int delay, int flight, float tx, float ty, float tz) {
            this.targetId = targetId;
            this.delay = delay;
            this.flight = flight;
            this.tx = tx;
            this.ty = ty;
            this.tz = tz;
        }
    }

    final int attackerId;
    final int type;
    final long seed;
    final float fx;
    final float fy;
    final float fz;
    final float lx;
    final float ly;
    final float lz;
    final float size;
    final List<Shard> shards;

    public StrikeFxPacket(int attackerId, int type, long seed, float fx, float fy, float fz,
                          float lx, float ly, float lz, float size, List<Shard> shards) {
        this.attackerId = attackerId;
        this.type = type;
        this.seed = seed;
        this.fx = fx;
        this.fy = fy;
        this.fz = fz;
        this.lx = lx;
        this.ly = ly;
        this.lz = lz;
        this.size = size;
        this.shards = shards;
    }

    public static void encode(StrikeFxPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.attackerId);
        buf.writeByte(m.type);
        buf.writeLong(m.seed);
        buf.writeFloat(m.fx);
        buf.writeFloat(m.fy);
        buf.writeFloat(m.fz);
        buf.writeFloat(m.lx);
        buf.writeFloat(m.ly);
        buf.writeFloat(m.lz);
        buf.writeFloat(m.size);
        buf.writeByte(m.shards.size());
        for (Shard s : m.shards) {
            buf.writeVarInt(s.targetId + 1);
            buf.writeByte(s.delay);
            buf.writeByte(s.flight);
            buf.writeFloat(s.tx);
            buf.writeFloat(s.ty);
            buf.writeFloat(s.tz);
        }
    }

    public static StrikeFxPacket decode(FriendlyByteBuf buf) {
        int attacker = buf.readVarInt();
        int type = buf.readByte();
        long seed = buf.readLong();
        float fx = buf.readFloat();
        float fy = buf.readFloat();
        float fz = buf.readFloat();
        float lx = buf.readFloat();
        float ly = buf.readFloat();
        float lz = buf.readFloat();
        float size = buf.readFloat();
        int n = buf.readByte();
        List<Shard> shards = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int target = buf.readVarInt() - 1;
            int delay = buf.readByte();
            int flight = buf.readByte();
            shards.add(new Shard(target, delay, flight, buf.readFloat(), buf.readFloat(), buf.readFloat()));
        }
        return new StrikeFxPacket(attacker, type, seed, fx, fy, fz, lx, ly, lz, size, shards);
    }

    public static void handle(StrikeFxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> NexusStrikeFx.spawn(msg)));
        ctx.get().setPacketHandled(true);
    }
}
