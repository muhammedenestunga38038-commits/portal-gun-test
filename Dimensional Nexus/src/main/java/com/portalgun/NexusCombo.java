package com.portalgun;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Nexus Sword sol tik kombosu (sunucu yetkili): 1. savurus Circular Slash, 2. Cross Slash, 3. Energy Ring.
 * Kombo, 2 saniye (40 tik) savurmayan oyuncuda basa doner. Efektlerin kendisi yalnizca gorsel; hasar vanilla
 * saldiri yolundan gelir. Tek istisna Energy Ring: halkadan cikan kucuk kristal parcalari yakindaki dusmanlara
 * yonelir ve burada zamanlanan bir hasar uygular.
 *
 * Denge: tum parcalarin TOPLAM hasari ringTotalDamage ayaridir (parca sayisina bolunur); birden cok hedef varsa
 * paylasilir. Iki Energy Ring hasari arasinda en az ringCooldownTicks gecmesi gerekir. Ayarlar:
 * config/dimensional-nexus-common.toml [nexus_ring].
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NexusCombo {
    public static final int RING = 2;
    private static final int COMBO_WINDOW = 40;
    private static final int ABILITY_WINDOW = 5;
    private static final int MAX_TARGETS = 3;

    private static final class Combo {
        long last = -1000L;
        long ability = -1000L;
        long lastRing = -1000L;
        int count;
    }

    private static final class Hit {
        final UUID target;
        final float damage;
        final long due;

        Hit(UUID target, float damage, long due) {
            this.target = target;
            this.damage = damage;
            this.due = due;
        }
    }

    private static final Map<UUID, Combo> COMBOS = new HashMap<>();
    private static final Map<UUID, List<Hit>> HITS = new HashMap<>();

    private NexusCombo() {
    }

    private static Combo combo(ServerPlayer player) {
        return COMBOS.computeIfAbsent(player.getUUID(), k -> new Combo());
    }

    /** Bu savurma bir yetenek ya da sag tik etkilesimi (Z, dalga, kapi, koylu...) : sol tik kombosuna sayilmaz. */
    public static void markAbility(ServerPlayer player) {
        combo(player).ability = player.level().getGameTime();
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            markAbility(p);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            markAbility(p);
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            markAbility(p);
        }
    }

    /** NexusSwordItem.onEntitySwing (sunucu): oyuncu kilicini savurdu. */
    public static void onAttackSwing(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        Combo c = combo(player);
        if (now - c.ability <= ABILITY_WINDOW || now - c.last < 3L) {
            return;
        }
        if (now - c.last > COMBO_WINDOW) {
            c.count = 0;
        }
        c.last = now;
        int type = c.count;
        c.count = (c.count + 1) % 3;

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        LivingEntity main = findTarget(player, eye, look);
        Vec3 focus;
        double size = 1.0;
        if (main != null) {
            focus = main.getBoundingBox().getCenter();
            size = Math.max(0.85, Math.min(1.5, Math.max(main.getBbWidth(), main.getBbHeight() * 0.5)));
        } else {
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(3.4)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                focus = hit.getLocation().subtract(look.scale(0.45));
            } else {
                focus = eye.add(look.scale(2.7)).add(0.0, -0.2, 0.0);
            }
        }
        double gap = focus.distanceTo(eye);
        if (gap < 1.8) {
            focus = focus.add(look.scale(1.8 - gap)); // dipteki hedefte efekt kameranin icine dusmesin
        }

        List<StrikeFxPacket.Shard> shards = type == RING ? planShards(player, level, c, now, focus, main) : new ArrayList<>();
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new StrikeFxPacket(player.getId(), type, level.random.nextLong(), (float) focus.x, (float) focus.y,
                        (float) focus.z, (float) look.x, (float) look.y, (float) look.z, (float) size, shards));
    }

    /** Bakis dogrultusundaki en yakin canli varlik (yakin dovus menzili). */
    private static LivingEntity findTarget(ServerPlayer player, Vec3 eye, Vec3 look) {
        double reach = 4.2;
        Vec3 end = eye.add(look.scale(reach));
        AABB box = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        LivingEntity best = null;
        double bestD = reach * reach;
        for (Entity e : player.level().getEntities(player, box, t -> t instanceof LivingEntity && t.isAlive() && !t.isSpectator())) {
            AABB bb = e.getBoundingBox().inflate(0.2);
            if (bb.contains(eye)) {
                return (LivingEntity) e;
            }
            java.util.Optional<Vec3> hit = bb.clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceToSqr(hit.get());
                if (d < bestD) {
                    bestD = d;
                    best = (LivingEntity) e;
                }
            }
        }
        return best;
    }

    /** Dalga / Nexus Slash ile ayni hedef kurali: kendisi, olmus, izleyici, saldirisi kapali oyuncu ve evcil hayvani haric. */
    static boolean canHit(LivingEntity e, ServerPlayer owner) {
        if (e == owner || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand) {
            return false;
        }
        if (e instanceof Player target && !owner.canHarmPlayer(target)) {
            return false;
        }
        return !(e instanceof TamableAnimal pet && pet.isOwnedBy(owner));
    }

    /**
     * Energy Ring parcalarinin plani: yaricap icindeki en yakin en cok MAX_TARGETS dusman secilir, parcalar
     * (en yakindan baslayarak) dusmanlara dagitilir. Her parca farkli bir tikte ayrilir ve mesafeye gore ucar;
     * hasar tam varis tikinde uygulanir. Hedef yoksa (ya da halka bekleme suresindeyse) parcalar hedefsiz,
     * yalnizca gorsel olarak dagilir.
     */
    private static List<StrikeFxPacket.Shard> planShards(ServerPlayer player, ServerLevel level, Combo c, long now,
                                                         Vec3 focus, LivingEntity main) {
        int n = NexusConfig.ringShardCount();
        List<StrikeFxPacket.Shard> out = new ArrayList<>(n);
        List<LivingEntity> targets = new ArrayList<>();
        if (now - c.lastRing >= NexusConfig.ringCooldownTicks()) {
            double r = NexusConfig.ringSeekRadius();
            AABB box = new AABB(focus, focus).inflate(r);
            targets.addAll(level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> canHit(e, player) && e.distanceToSqr(player) <= 400.0 && e.distanceToSqr(focus) <= r * r));
            targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(focus)));
            if (main != null && canHit(main, player)) {
                targets.remove(main);
                targets.add(0, main);
            }
            while (targets.size() > MAX_TARGETS) {
                targets.remove(targets.size() - 1);
            }
            if (!targets.isEmpty()) {
                c.lastRing = now;
            }
        }
        float damage = (float) (NexusConfig.ringTotalDamage() / n);
        RandomSource rnd = level.random;
        List<Hit> pending = null;
        for (int i = 0; i < n; i++) {
            int delay = 2 + i + rnd.nextInt(2);
            if (targets.isEmpty()) {
                out.add(new StrikeFxPacket.Shard(-1, delay, 8, 0.0F, 0.0F, 0.0F));
                continue;
            }
            LivingEntity t = targets.get(i % targets.size());
            Vec3 tc = t.getBoundingBox().getCenter();
            int flight = Mth.clamp((int) Math.round((tc.distanceTo(focus) + 0.8) / 0.85) + rnd.nextInt(3), 5, 12);
            out.add(new StrikeFxPacket.Shard(t.getId(), delay, flight, (float) tc.x, (float) tc.y, (float) tc.z));
            if (pending == null) {
                pending = HITS.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
            }
            pending.add(new Hit(t.getUUID(), damage, now + delay + flight));
        }
        return out;
    }

    /** Zamani gelen parca isabetlerini uygular (oyuncunun sunucu tikinde). */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        List<Hit> list = HITS.get(player.getUUID());
        if (list == null) {
            return;
        }
        if (!player.isAlive() || !(player.level() instanceof ServerLevel level)) {
            HITS.remove(player.getUUID());
            return;
        }
        long now = level.getGameTime();
        Iterator<Hit> it = list.iterator();
        while (it.hasNext()) {
            Hit h = it.next();
            if (now >= h.due) {
                it.remove();
                apply(player, level, h);
            }
        }
        if (list.isEmpty()) {
            HITS.remove(player.getUUID());
        }
    }

    private static void apply(ServerPlayer player, ServerLevel level, Hit h) {
        Entity e = level.getEntity(h.target);
        if (!(e instanceof LivingEntity target) || !canHit(target, player) || target.distanceToSqr(player) > 900.0) {
            return;
        }
        // Ardisik kucuk darbeler vanilla "hasar bagisikligi"na takilmasin; itme de uygulanmasin (hedef kaymasin)
        target.invulnerableTime = 0;
        Vec3 motion = target.getDeltaMovement();
        if (target.hurt(level.damageSources().playerAttack(player), h.damage)) {
            target.setDeltaMovement(motion);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.NEXUS_HIT.get(),
                    SoundSource.PLAYERS, 0.45F, 1.35F + level.random.nextFloat() * 0.4F);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        COMBOS.remove(id);
        HITS.remove(id);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COMBOS.clear();
        HITS.clear();
    }
}
