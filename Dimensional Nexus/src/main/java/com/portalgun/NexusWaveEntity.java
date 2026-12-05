package com.portalgun;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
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
 * Nexus Dalgasi: kilicin sag tik yetenegi. Ileri dogru ilerleyen mor enerji hilali.
 * Hasar ve carpisma yalnizca sunucuda islenir; istemci sadece goruntuyu (hareket + parcacik) simule eder.
 * Hasar, menzil, genislik ve itme NexusConfig'den okunur.
 */
public class NexusWaveEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_LIFE =
            SynchedEntityData.defineId(NexusWaveEntity.class, EntityDataSerializers.INT);
    private static final double SPEED = 1.2;

    private UUID ownerId;
    private final Set<Integer> hitIds = new HashSet<>();
    private boolean expired;

    public NexusWaveEntity(EntityType<? extends NexusWaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public int getLife() {
        return this.entityData.get(DATA_LIFE);
    }

    /** Sunucuda dalgayi oyuncunun bakis yonunde baslatir. */
    public static void cast(ServerLevel level, Player player) {
        NexusWaveEntity wave = PortalGunMod.NEXUS_WAVE.get().create(level);
        if (wave == null) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        wave.ownerId = player.getUUID();
        wave.entityData.set(DATA_LIFE, (int) Math.ceil(NexusConfig.waveRange() / SPEED));
        Vec3 pos = player.getEyePosition().add(look.scale(1.1)).subtract(0.0, 0.45, 0.0);
        wave.setPos(pos.x, pos.y, pos.z);
        wave.setDeltaMovement(look.scale(SPEED));
        level.addFreshEntity(wave);

        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NEXUS_CAST.get(),
                SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.NEXUS_WAVE.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        level.sendParticles(NexusFx.PURPLE, pos.x, pos.y, pos.z, 16, 0.5, 0.3, 0.5, 0.05);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 8, 0.4, 0.2, 0.4, 0.06);
    }

    @Override
    public void tick() {
        this.tickCount++;
        Vec3 vel = getDeltaMovement();
        Level level = level();

        if (level.isClientSide) {
            setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);
            clientTrail();
            return;
        }
        if (expired || this.tickCount > getLife()) {
            burst(position());
            discard();
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        Vec3 start = position();
        Vec3 end = start.add(vel);

        BlockHitResult block = sl.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        boolean blocked = block.getType() != HitResult.Type.MISS;
        Vec3 stop = blocked ? block.getLocation() : end;

        double halfWidth = NexusConfig.waveWidth() / 2.0;
        AABB box = new AABB(start, stop).inflate(halfWidth, 0.7, halfWidth);
        Entity owner = ownerId == null ? null : sl.getEntity(ownerId);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, e -> canHit(e, owner))) {
            if (hitIds.add(target.getId())) {
                damage(sl, target, owner, vel);
            }
        }

        if (blocked) {
            burst(stop);
            discard();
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

    private void damage(ServerLevel sl, LivingEntity target, Entity owner, Vec3 vel) {
        DamageSource source = owner instanceof Player p ? sl.damageSources().playerAttack(p) : sl.damageSources().magic();
        if (target.hurt(source, (float) NexusConfig.waveDamage())) {
            Vec3 dir = vel.normalize();
            target.knockback(NexusConfig.waveKnockback(), -dir.x, -dir.z);
            target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.25, 0.0));
            target.hurtMarked = true;
            double y = target.getY() + target.getBbHeight() * 0.5;
            sl.sendParticles(NexusFx.PURPLE, target.getX(), y, target.getZ(), 14, 0.35, 0.4, 0.35, 0.06);
            sl.sendParticles(ParticleTypes.END_ROD, target.getX(), y, target.getZ(), 8, 0.3, 0.35, 0.3, 0.1);
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.NEXUS_HIT.get(),
                    SoundSource.PLAYERS, 0.9F, 0.85F);
        }
    }

    /** Dalganin sonu: mor isik patlamasi. */
    private void burst(Vec3 p) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(NexusFx.NEON, p.x, p.y, p.z, 22, 0.5, 0.4, 0.5, 0.08);
            sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 12, 0.4, 0.3, 0.4, 0.14);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 14, 0.4, 0.3, 0.4, 0.2);
        }
    }

    /** Istemci: hilalin kavsi boyunca mor iz ve kivilcimlar (ag trafigi yok). */
    private void clientTrail() {
        Vec3 vel = getDeltaMovement();
        Vec3 fwd = new Vec3(vel.x, 0.0, vel.z);
        if (fwd.lengthSqr() < 1.0E-4) {
            return;
        }
        fwd = fwd.normalize();
        Vec3 right = fwd.cross(new Vec3(0.0, 1.0, 0.0));
        double w = NexusConfig.waveWidth() * 0.5 * (0.7 + 0.05 * this.tickCount);
        for (int k = -3; k <= 3; k++) {
            double s = k / 3.0;
            Vec3 p = position().add(right.scale(s * w)).subtract(fwd.scale(s * s * w * 0.55));
            level().addParticle(NexusFx.PURPLE, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            if ((k + this.tickCount) % 3 == 0) {
                level().addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, vel.x * 0.06, 0.01, vel.z * 0.06);
            }
        }
        if (this.tickCount % 2 == 0) {
            Vec3 p = position().subtract(fwd.scale(0.6));
            level().addParticle(ParticleTypes.PORTAL, p.x, p.y, p.z, -vel.x * 0.3, 0.1, -vel.z * 0.3);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_LIFE, 14);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        expired = true; // dalga dunyadan yuklenirse hemen kaybolur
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
