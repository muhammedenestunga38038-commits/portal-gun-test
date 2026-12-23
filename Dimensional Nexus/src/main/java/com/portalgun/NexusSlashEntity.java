package com.portalgun;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Z - Nexus Slash (Boyutsal Kesik): oyuncunun onunden firlayan genis, kavisli boyutsal enerji kesigi.
 * Faz 0 = ucus (delerek ilerler, yolundaki herkese vurur), Faz 1 = carpisma (catlaklar + patlama, ~0.7 sn).
 * Hasar, carpisma ve patlama YALNIZCA sunucuda hesaplanir; istemci sadece hareket eder. Gorunum tamamen NexusSlashFx'te
 * (vanilla parcacik kullanilmaz).
 * Hasar/menzil/genislik/itme NexusConfig'deki "nexus_slash" bolumunden okunur (normal saldiridan bagimsiz).
 */
public class NexusSlashEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(NexusSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE_START =
            SynchedEntityData.defineId(NexusSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FACE =
            SynchedEntityData.defineId(NexusSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFE =
            SynchedEntityData.defineId(NexusSlashEntity.class, EntityDataSerializers.INT);

    public static final int IMPACT_TICKS = 14;
    private static final double SPEED = 1.6;

    private UUID ownerId;
    private final Set<Integer> hitIds = new HashSet<>();
    private boolean expired;

    public NexusSlashEntity(EntityType<? extends NexusSlashEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public int getPhaseStart() {
        return this.entityData.get(DATA_PHASE_START);
    }

    public int getLife() {
        return this.entityData.get(DATA_LIFE);
    }

    public Direction getFace() {
        return Direction.from3DDataValue(this.entityData.get(DATA_FACE));
    }

    /** Sunucuda kesigi oyuncunun bakis yonunde baslatir. */
    public static void cast(ServerLevel level, Player player) {
        NexusSlashEntity slash = PortalGunMod.NEXUS_SLASH.get().create(level);
        if (slash == null) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        slash.ownerId = player.getUUID();
        slash.entityData.set(DATA_LIFE, (int) Math.ceil(NexusConfig.slashRange() / SPEED));
        Vec3 pos = player.getEyePosition().add(look.scale(1.4)).subtract(0.0, 0.45, 0.0);
        slash.setPos(pos.x, pos.y, pos.z);
        slash.setDeltaMovement(look.scale(SPEED));
        level.addFreshEntity(slash);

        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NEXUS_SLASH_CAST.get(),
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @Override
    public void tick() {
        this.tickCount++;
        Level level = level();
        int phase = getPhase();

        if (level.isClientSide) {
            if (phase == 0) {
                Vec3 v = getDeltaMovement();
                setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
            }
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        if (phase == 1) {
            if (sl.getGameTime() - getPhaseStart() >= IMPACT_TICKS) {
                discard();
            }
            return;
        }
        if (expired || this.tickCount > getLife()) {
            impact(sl, position(), Direction.UP);
            return;
        }

        Vec3 vel = getDeltaMovement();
        Vec3 start = position();
        Vec3 end = start.add(vel);
        BlockHitResult block = sl.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        boolean blocked = block.getType() != HitResult.Type.MISS;
        Vec3 stop = blocked ? block.getLocation() : end;

        double halfWidth = NexusConfig.slashWidth() / 2.0;
        AABB box = new AABB(start, stop).inflate(halfWidth, 1.0, halfWidth);
        Entity owner = ownerId == null ? null : sl.getEntity(ownerId);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, e -> canHit(e, owner))) {
            if (hitIds.add(target.getId())) {
                damage(sl, target, owner, vel, NexusConfig.slashDamage(), NexusConfig.slashKnockback());
            }
        }

        if (blocked) {
            impact(sl, stop, block.getDirection());
            return;
        }
        setPos(end.x, end.y, end.z);
    }

    private boolean canHit(LivingEntity e, Entity owner) {
        if (e == owner || !e.isAlive() || e.isSpectator()) {
            return false;
        }
        if (e instanceof Player target && owner instanceof Player attacker && !attacker.canHarmPlayer(target)) {
            return false;
        }
        return !(e instanceof TamableAnimal pet && owner instanceof LivingEntity living && pet.isOwnedBy(living));
    }

    private void damage(ServerLevel sl, LivingEntity target, Entity owner, Vec3 dirVec, double amount, double knock) {
        DamageSource source = owner instanceof Player p ? sl.damageSources().playerAttack(p) : sl.damageSources().magic();
        if (target.hurt(source, (float) amount)) {
            Vec3 dir = dirVec.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : dirVec.normalize();
            target.knockback(knock, -dir.x, -dir.z);
            target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.3, 0.0));
            target.hurtMarked = true;
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.NEXUS_HIT.get(),
                    SoundSource.PLAYERS, 0.9F, 0.8F);
        }
    }

    /** Carpisma / menzil sonu: catlak + patlama fazi. Alan hasari (slashDamage'in %60'i). */
    private void impact(ServerLevel sl, Vec3 p, Direction face) {
        setPos(p.x, p.y, p.z);
        setDeltaMovement(Vec3.ZERO);
        this.entityData.set(DATA_FACE, face.get3DDataValue());
        this.entityData.set(DATA_PHASE_START, (int) sl.getGameTime());
        this.entityData.set(DATA_PHASE, 1);

        double r = NexusConfig.slashImpactRadius();
        Entity owner = ownerId == null ? null : sl.getEntity(ownerId);
        AABB area = AABB.ofSize(p, r * 2.0, r * 2.0, r * 2.0);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, e -> canHit(e, owner))) {
            if (target.position().distanceTo(p) <= r + target.getBbWidth() && hitIds.add(target.getId())) {
                Vec3 away = target.position().subtract(p);
                damage(sl, target, owner, away, NexusConfig.slashDamage() * 0.6, NexusConfig.slashKnockback() * 0.8);
            }
        }
        sl.playSound(null, p.x, p.y, p.z, ModSounds.NEXUS_SLASH_IMPACT.get(), SoundSource.PLAYERS, 1.1F, 1.0F);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
        this.entityData.define(DATA_PHASE_START, 0);
        this.entityData.define(DATA_FACE, Direction.UP.get3DDataValue());
        this.entityData.define(DATA_LIFE, 15);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        expired = true; // dunyadan yuklenirse hemen sona erer
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
