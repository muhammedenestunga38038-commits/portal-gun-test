package com.portalgun;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

/**
 * Duvara/zemine/tavana yapisan 1x2'lik portal. Gorunumu PortalRenderer cizer.
 * normal = portalin baktigi yon, up = portalin uzun (2 blok) ekseni.
 * BLUE = mor (sag tik), ORANGE = pembe (sol tik) portal.
 */
public class PortalEntity extends Entity {
    public static final int BLUE = 0;
    public static final int ORANGE = 1;

    private static final String CD_TAG = "PortalGunCooldown";
    private static final DustParticleOptions BLUE_DUST =
            new DustParticleOptions(new Vector3f(0.55F, 0.25F, 1.0F), 1.0F);
    private static final DustParticleOptions ORANGE_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.3F, 0.8F), 1.0F);

    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(PortalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_NORMAL =
            SynchedEntityData.defineId(PortalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_UP =
            SynchedEntityData.defineId(PortalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BOOST =
            SynchedEntityData.defineId(PortalEntity.class, EntityDataSerializers.BOOLEAN);
    /** Kapanis animasyonunun basladigi oyun tiki (-1 = kapanmiyor). Istemci animasyonu bunu okur. */
    private static final EntityDataAccessor<Integer> DATA_CLOSE_START =
            SynchedEntityData.defineId(PortalEntity.class, EntityDataSerializers.INT);

    /** Kapanis animasyonu suresi (tik). Acilis: ~8 tik (renderer). */
    public static final int CLOSE_TICKS = 6;
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(PortalEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private int color = BLUE;
    private Direction normal = Direction.NORTH;
    private Direction up = Direction.UP;
    private UUID owner = new UUID(0L, 0L);
    private boolean pendingDiscard = false;

    public PortalEntity(EntityType<? extends PortalEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setup(int color, Direction normal, Direction up, UUID owner, boolean boost) {
        this.color = color;
        this.normal = normal;
        this.up = up;
        this.owner = owner;
        this.entityData.set(DATA_COLOR, color);
        this.entityData.set(DATA_NORMAL, normal.get3DDataValue());
        this.entityData.set(DATA_UP, up.get3DDataValue());
        this.entityData.set(DATA_BOOST, boost);
        this.entityData.set(DATA_OWNER, Optional.of(owner));
    }

    public UUID getOwner() {
        return owner;
    }

    // Istemci tarafi (renderer, ekran) bunlari senkron veriden okur.
    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public Direction getNormal() {
        return Direction.from3DDataValue(this.entityData.get(DATA_NORMAL));
    }

    public Direction getUp() {
        return Direction.from3DDataValue(this.entityData.get(DATA_UP));
    }

    public boolean isBoosted() {
        return this.entityData.get(DATA_BOOST);
    }

    public int getCloseStart() {
        return this.entityData.get(DATA_CLOSE_START);
    }

    public boolean isClosing() {
        return getCloseStart() >= 0;
    }

    /**
     * Portali aninda silmek yerine kapanis animasyonuna sokar (CLOSE_TICKS sonra silinir).
     * Kapanirken isinlanma olmaz, kayitta "kapali" sayilir ve panel durumu hemen guncellenir.
     */
    public void beginClose() {
        if (level().isClientSide || isClosing()) {
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        this.entityData.set(DATA_CLOSE_START, (int) sl.getGameTime());
        Vec3 c = getBoundingBox().getCenter();
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 24, 0.3, 0.7, 0.3, 0.12);
        play(sl, c.x, c.y, c.z, ModSounds.OVERDRIVE_OFF.get(), 0.45F, 1.6F);
        PortalRegistry.refresh(this);
    }

    public UUID getSyncedOwner() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    // ---------------------------------------------------------------- yerlestirme

    public enum PlaceResult { OK, MISS, INVALID }

    public static PlaceResult place(ServerLevel level, Player player, int color, boolean overdrive) {
        DustParticleOptions dust = color == BLUE ? BLUE_DUST : ORANGE_DUST;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        double range = overdrive ? 128.0 : 64.0;
        Vec3 end = eye.add(look.scale(range));
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        right = right.normalize();
        Vec3 upv = right.cross(look).normalize();
        // Namlu ucu: gozun ~1.25 blok onunde, hafif sagda ve asagida
        Vec3 start = eye.add(look.scale(1.25)).add(right.scale(0.2)).subtract(upv.scale(0.42));

        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

        // Ateslemeler: namlu patlamasi (mor + pembe) ve sesler
        muzzleBurst(level, start, look, right, upv, overdrive);
        play(level, player.getX(), player.getY(), player.getZ(), ModSounds.FIRE.get(), 0.8F, color == BLUE ? 1.1F : 0.9F);
        play(level, player.getX(), player.getY(), player.getZ(), ModSounds.FIRE_ZAP.get(), 0.6F, 1.0F);
        if (overdrive) {
            play(level, player.getX(), player.getY(), player.getZ(), ModSounds.FIRE_OVERDRIVE.get(), 0.8F, 1.0F);
            play(level, player.getX(), player.getY(), player.getZ(), ModSounds.FIRE_ZAP.get(), 0.7F, 0.7F);
        }

        if (hit.getType() == HitResult.Type.MISS) {
            beam(level, start, end, dust, overdrive);
            return PlaceResult.MISS;
        }
        beam(level, start, hit.getLocation(), dust, overdrive);

        Direction n = hit.getDirection();
        BlockPos b1 = hit.getBlockPos();

        // Duvarda portal dikey (2 blok yukari/asagi). Tavan ve zeminde 2 bloklu eksen once oyuncunun
        // baktigi yon, olmazsa ona dik yon denenir (onceden sadece bakilan yon deneniyordu).
        List<Direction> axes = new ArrayList<>();
        if (n.getAxis().isVertical()) {
            Direction facing = player.getDirection();
            axes.add(facing);
            axes.add(facing.getClockWise());
        } else {
            axes.add(Direction.UP);
        }
        boolean plusFirst = n.getAxis().isVertical()
                || hit.getLocation().y - b1.getY() >= 0.5;

        for (Direction u : axes) {
            for (int s : plusFirst ? new int[] {1, -1} : new int[] {-1, 1}) {
                BlockPos b2 = b1.relative(u, s);
                if (!canHold(level, b1, n) || !canHold(level, b2, n)) {
                    continue;
                }
                Vec3 mid = Vec3.atCenterOf(b1).add(Vec3.atCenterOf(b2)).scale(0.5);
                Vec3 center = mid.add(vec(n).scale(0.52));

                // Baska bir portalin ustune gelmesin (kendi eski portali haric)
                AABB area = new AABB(center, center).inflate(1.2);
                boolean overlap = !level.getEntitiesOfClass(PortalEntity.class, area,
                        p -> !(p.owner.equals(player.getUUID()) && p.color == color)
                                && p.normal == n
                                && p.getBoundingBox().getCenter().distanceTo(center) < 1.1).isEmpty();
                if (overlap) {
                    continue;
                }

                removeOld(level.getServer(), player.getUUID(), color);
                PortalEntity portal = PortalGunMod.PORTAL.get().create(level);
                if (portal == null) {
                    return PlaceResult.INVALID;
                }
                portal.setup(color, n, u, player.getUUID(), overdrive);
                portal.setPos(center.x, center.y - 0.05, center.z);
                level.addFreshEntity(portal);

                Vec3 fp = center.add(vec(n).scale(0.3));
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, fp.x, fp.y, fp.z, overdrive ? 50 : 30, 0.35, 0.7, 0.35, 0.08);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OBSIDIAN.defaultBlockState()),
                        fp.x, fp.y, fp.z, overdrive ? 24 : 14, 0.3, 0.6, 0.3, 0.12);
                // Acilis halkasi: portal kenarindan disa dogru kivilcim demeti (acilis animasyonuyla ayni anda)
            Vec3 uv = vec(u);
            Vec3 rv = vec(n).cross(uv);
            int ringN = overdrive ? 28 : 18;
            for (int k = 0; k < ringN; k++) {
                double ang = Math.PI * 2.0 * k / ringN;
                Vec3 edge = rv.scale(Math.cos(ang) * 0.5).add(uv.scale(Math.sin(ang)));
                Vec3 pp = center.add(edge);
                Vec3 v = edge.normalize().scale(0.6).add(vec(n).scale(0.5)).normalize();
                level.sendParticles(ParticleTypes.END_ROD, pp.x, pp.y, pp.z, 0, v.x, v.y, v.z, 0.12);
            }
            play(level, center.x, center.y, center.z, ModSounds.PORTAL_OPEN.get(), 0.9F, color == BLUE ? 1.0F : 0.85F);
                return PlaceResult.OK;
            }
        }
        play(level, player.getX(), player.getY(), player.getZ(), ModSounds.FAIL.get(), 0.7F, 1.0F);
        return PlaceResult.INVALID;
    }

    /** Oyuncuya ait butun portallari (tum boyutlarda) kapatir; kapatilan sayisini dondurur. */
    public static int closeAll(MinecraftServer server, UUID owner) {
        int count = 0;
        for (ServerLevel l : server.getAllLevels()) {
            List<? extends PortalEntity> mine = l.getEntities(EntityTypeTest.forClass(PortalEntity.class),
                    q -> q.owner.equals(owner));
            for (PortalEntity p : mine) {
                if (!p.isClosing()) {
                    p.beginClose();
                    count++;
                }
            }
        }
        return count;
    }

    private static void play(ServerLevel level, double x, double y, double z, SoundEvent event, float volume, float pitch) {
        level.playSound(null, x, y, z, event, SoundSource.PLAYERS, volume, pitch);
    }

    /** Enerji patlamasi: parcaciklar namlu ucundan baslar ve bakilan yone dogru firlar. */
    private static void muzzleBurst(ServerLevel level, Vec3 p, Vec3 look, Vec3 right, Vec3 up, boolean overdrive) {
        RandomSource rnd = level.getRandom();
        int count = overdrive ? 10 : 5;
        for (int i = 0; i < count; i++) {
            Vec3 dir = look.add(right.scale((rnd.nextDouble() - 0.5) * 0.3))
                    .add(up.scale((rnd.nextDouble() - 0.5) * 0.3)).normalize();
            // count = 0 -> (dx,dy,dz) hiz yonu olarak kullanilir
            level.sendParticles(ParticleTypes.DRAGON_BREATH, p.x, p.y, p.z, 0,
                    dir.x, dir.y, dir.z, 0.18 + rnd.nextDouble() * 0.22);
            level.sendParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, 0,
                    dir.x, dir.y, dir.z, 1.4 + rnd.nextDouble() * 1.2);
        }
        if (overdrive) {
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 0,
                    look.x, look.y, look.z, 0.35);
        }
    }

    /**
     * Portal yuzeyi: tam (1x1x1) katı bloklar. Tavan, zemin ve duvarlarda gecerlidir.
     * Yarim blok (SlabBlock) kabul edilmez; merdiven, cit gibi kismi sekilli bloklar da tam blok olmadigi icin reddedilir.
     */
    public static boolean isSurface(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !(state.getBlock() instanceof SlabBlock) && state.isCollisionShapeFullBlock(level, pos);
    }

    private static boolean canHold(ServerLevel level, BlockPos pos, Direction face) {
        if (!isSurface(level, pos)) {
            return false;
        }
        BlockPos front = pos.relative(face);
        return level.getBlockState(front).getCollisionShape(level, front).isEmpty();
    }

    private static void removeOld(MinecraftServer server, UUID owner, int color) {
        for (ServerLevel l : server.getAllLevels()) {
            List<? extends PortalEntity> old = l.getEntities(EntityTypeTest.forClass(PortalEntity.class),
                    q -> q.owner.equals(owner) && q.color == color);
            for (PortalEntity p : old) {
                p.beginClose();
            }
        }
    }

    private static void beam(ServerLevel level, Vec3 from, Vec3 to, DustParticleOptions dust, boolean overdrive) {
        Vec3 dir = to.subtract(from);
        double len = dir.length();
        if (len < 0.1) {
            return;
        }
        Vec3 step = dir.normalize().scale(0.6);
        int count = (int) Math.min(len / 0.6, overdrive ? 220 : 120);
        for (int i = 0; i < count; i++) {
            Vec3 p = from.add(step.scale(i));
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static Vec3 vec(Direction d) {
        return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
    }

    // ---------------------------------------------------------------- tick

    @Override
    public void tick() {
        if (level().isClientSide) {
            this.tickCount++; // acilis animasyonu yasi (super.tick() cagrilmadigi icin elle)
            clientParticles();
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        long time = sl.getGameTime();

        if (pendingDiscard) {
            discard();
            return;
        }
        if (isClosing()) {
            if (time - getCloseStart() >= CLOSE_TICKS) {
                discard();
            }
            return; // kapanirken isinlanma yok
        }
        if (time % 10 == 0 && !stillValid(sl)) {
            beginClose();
            return;
        }

        List<Entity> nearby = sl.getEntities(this, getBoundingBox().inflate(2.0),
                e -> !(e instanceof PortalEntity) && !(e instanceof HangingEntity)
                        && e.isAlive() && !e.isSpectator() && !e.isPassenger());
        if (nearby.isEmpty()) {
            return;
        }

        Vec3 c = getBoundingBox().getCenter();
        Vec3 n = vec(normal);
        Vec3 u = vec(up);
        Vec3 r = n.cross(u);
        PortalEntity partner = null;
        boolean searched = false;

        for (Entity e : nearby) {
            if (!inZone(e, c, n, u, r)) {
                continue;
            }
            CompoundTag data = e.getPersistentData();
            if (data.getLong(CD_TAG) > time) {
                data.putLong(CD_TAG, time + 10); // cikis portalinda dururken tekrar isinlanmasin
                continue;
            }
            if (!searched) {
                partner = findPartner(sl);
                searched = true;
            }
            if (partner == null) {
                continue;
            }
            send(e, partner, time);
        }
    }

    private boolean inZone(Entity e, Vec3 c, Vec3 n, Vec3 u, Vec3 r) {
        AABB b = e.getBoundingBox();
        Vec3 rel = b.getCenter().subtract(c);
        double size = switch (normal.getAxis()) {
            case X -> b.getXsize();
            case Y -> b.getYsize();
            default -> b.getZsize();
        };
        double depth = rel.dot(n) - size / 2.0;
        if (depth > 0.15 || depth < -0.6) {
            return false;
        }
        return Math.abs(rel.dot(r)) <= 0.55 && Math.abs(rel.dot(u)) <= 1.0;
    }

    private PortalEntity findPartner(ServerLevel sl) {
        List<? extends PortalEntity> list = sl.getEntities(EntityTypeTest.forClass(PortalEntity.class),
                p -> p != this && p.isAlive() && !p.isClosing() && p.owner.equals(owner) && p.color != color);
        return list.isEmpty() ? null : list.get(0);
    }

    private void send(Entity e, PortalEntity exit, long now) {
        Vec3 ec = exit.getBoundingBox().getCenter();
        Direction en = exit.normal;
        double w = e.getBbWidth();
        double h = e.getBbHeight();

        double x = ec.x;
        double z = ec.z;
        double y;
        if (en.getAxis().isHorizontal()) {
            x += en.getStepX() * (w / 2.0 + 0.1);
            z += en.getStepZ() * (w / 2.0 + 0.1);
            y = ec.y - 1.0; // portalin alt kenari
        } else if (en == Direction.UP) {
            y = ec.y + 0.05;
        } else {
            y = ec.y - h - 0.05;
        }

        float yaw = e.getYRot();
        if (normal.getAxis().isHorizontal() && en.getAxis().isHorizontal()) {
            yaw += en.toYRot() - normal.getOpposite().toYRot();
        }

        // Overdrive ile acilmis cikis portali: daha guclu firlatma
        boolean boosted = exit.isBoosted();
        double speed = Math.max(e.getDeltaMovement().length(), boosted ? 0.55 : 0.35);
        if (boosted) {
            speed *= 1.5;
        }
        speed = Math.min(speed, 3.5);
        Vec3 newVel = vec(en).scale(speed);

        e.getPersistentData().putLong(CD_TAG, now + 10);
        if (e instanceof ServerPlayer sp) {
            sp.connection.teleport(x, y, z, yaw, e.getXRot());
        } else {
            e.moveTo(x, y, z, yaw, e.getXRot());
        }
        e.setDeltaMovement(newVel);
        e.hurtMarked = true;
        e.fallDistance = 0.0F;

        ServerLevel sl = (ServerLevel) level();
        play(sl, x, y, z, ModSounds.TELEPORT.get(), 0.7F, 1.0F);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + h / 2.0, z, boosted ? 36 : 20, 0.3, 0.5, 0.3, 0.1);
    }

    private boolean stillValid(ServerLevel sl) {
        Vec3 c = getBoundingBox().getCenter();
        Vec3 base = c.subtract(vec(normal).scale(0.52));
        Vec3 u = vec(up);
        for (int s : new int[] {1, -1}) {
            BlockPos p = BlockPos.containing(base.add(u.scale(0.5 * s)));
            if (!isSurface(sl, p)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Istemci tarafi parcaciklar (ag trafigi yok): kenarda donen iki enerji izi, merkeze akan girdap parcaciklari.
     * Acilista/kapanista yogunluk artar; Overdrive'da daha yogun ve kivilcimli. Yalnizca yakindaki oyuncu varsa.
     */
    private void clientParticles() {
        if (level().getNearestPlayer(this, 40.0D) == null) {
            return;
        }
        boolean boost = isBoosted();
        boolean closing = isClosing();
        float age = this.tickCount;
        boolean opening = age < 8.0F;

        Vec3 c = getBoundingBox().getCenter();
        Vec3 n = vec(getNormal());
        Vec3 u = vec(getUp());
        Vec3 r = n.cross(u);
        boolean violet = getColor() == BLUE;
        DustParticleOptions dust = violet ? BLUE_DUST : ORANGE_DUST;
        double dir = violet ? 1.0 : -1.0;

        // kenarda donen enerji izleri (portalin dondugu yonle tutarli)
        int orbit = boost ? 3 : 2;
        for (int i = 0; i < orbit; i++) {
            double a = age * 0.42 * dir + i * (Math.PI * 2.0 / orbit);
            Vec3 p = c.add(r.scale(0.53 * Math.cos(a))).add(u.scale(1.03 * Math.sin(a))).add(n.scale(0.03));
            level().addParticle(dust, p.x, p.y, p.z, 0.0, 0.0, 0.0);
        }

        // merkeze akan girdap parcaciklari
        int stream = (opening || closing) ? 3 : (boost ? 2 : 1);
        if (random.nextInt(boost || opening || closing ? 1 : 2) == 0) {
            for (int i = 0; i < stream; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double rad = 0.9 + random.nextDouble() * 0.3;
                Vec3 p = c.add(r.scale(0.5 * rad * Math.cos(a))).add(u.scale(rad * Math.sin(a)))
                        .add(n.scale(0.15 + random.nextDouble() * 0.25));
                Vec3 v = c.add(n.scale(0.04)).subtract(p);
                level().addParticle(ParticleTypes.PORTAL, p.x, p.y, p.z, v.x, v.y, v.z);
            }
        }

        // Overdrive: portal yuzeyinden disari firlayan kivilcimlar
        if (boost && this.tickCount % 3 == 0) {
            double a = random.nextDouble() * Math.PI * 2.0;
            Vec3 p = c.add(r.scale(0.4 * Math.cos(a))).add(u.scale(0.85 * Math.sin(a)));
            Vec3 v = n.scale(0.07 + random.nextDouble() * 0.05);
            level().addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, v.x, v.y, v.z);
        }
    }

    // ---------------------------------------------------------------- sunucu kaydi (panel senkronu)

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!level().isClientSide) {
            PortalRegistry.add(this);
        }
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        if (!level().isClientSide) {
            PortalRegistry.remove(this);
        }
    }

    // ---------------------------------------------------------------- gorunurluk duzeltmesi

    /**
     * HATA DUZELTMESI: Varsayilan Entity#shouldRenderAtSqrDistance, kutu boyutunu (0.1) 64 ile carpip
     * ~6 blok sonrasinda varligi cizmeyi birakir; parcaciklar ayri sistem oldugu icin gorunmeye devam
     * ediyordu. Portali artik 512 bloga kadar ciziyoruz (istemcinin yukledigi chunk'larla sinirli).
     */
    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 512.0 * 512.0;
    }

    /** Kucuk kutu yerine portalin gercek boyutu (1x2) icin frustum culling kutusu. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.6);
    }

    // ---------------------------------------------------------------- entity boilerplate

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_COLOR, 0);
        this.entityData.define(DATA_NORMAL, Direction.NORTH.get3DDataValue());
        this.entityData.define(DATA_UP, Direction.UP.get3DDataValue());
        this.entityData.define(DATA_BOOST, false);
        this.entityData.define(DATA_CLOSE_START, -1);
        this.entityData.define(DATA_OWNER, Optional.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        color = tag.getInt("Color");
        normal = Direction.from3DDataValue(tag.getInt("Normal"));
        up = Direction.from3DDataValue(tag.getInt("Up"));
        if (tag.hasUUID("Owner")) {
            owner = tag.getUUID("Owner");
        }
        this.entityData.set(DATA_COLOR, color);
        this.entityData.set(DATA_NORMAL, normal.get3DDataValue());
        this.entityData.set(DATA_UP, up.get3DDataValue());
        this.entityData.set(DATA_BOOST, tag.getBoolean("Boost"));
        pendingDiscard = tag.getBoolean("Closing"); // kapanirken kaydedilmis portal geri gelmesin
        this.entityData.set(DATA_OWNER, Optional.of(owner));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Color", color);
        tag.putInt("Normal", normal.get3DDataValue());
        tag.putInt("Up", up.get3DDataValue());
        tag.putUUID("Owner", owner);
        tag.putBoolean("Boost", isBoosted());
        tag.putBoolean("Closing", isClosing());
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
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
