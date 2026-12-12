package com.portalgun;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Nexus Sword sol tik anime kesisleri (yalnizca gorsel; hasar sunucuda, vanilla saldiri yoluyla islenir).
 *
 * Uc efekt: 0 = Circular Slash (kavisli enerji yayi), 1 = Cross Slash (capraz iki kesik + parlama),
 * 2 = Energy Ring (hedef cevresinde halkalar, sivri parcalar, isik sutunu). Her savurusta bir onceki turden farkli
 * bir efekt secilir. Efektler dunya uzayinda, "serit" (kameraya donuk enerji seridi) ve "kristal parca" geometrisiyle
 * cizilir; partikul kullanilmaz. Ayni anda en fazla MAX_ACTIVE efekt, hepsi birkac yuz kose: FPS maliyeti ihmal edilir.
 *
 * Z (Nexus Slash) ve sag tik dalgasi kendi savurmalarini yaptiklarinda efekt uretilmez (isAbilitySwing).
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class NexusStrikeFx {
    private static final ResourceLocation STREAK = tex("fx_streak");
    private static final ResourceLocation SHARD = tex("fx_shard");
    private static final ResourceLocation FLASH = tex("fx_flash");

    private static final int MAX_ACTIVE = 12;
    private static final int[] LIFE = {10, 12, 14};
    private static final List<Fx> ACTIVE = new ArrayList<>();
    /** Varlik no -> {son efekt tiki, son efekt turu}. */
    private static final Map<Integer, long[]> LAST = new HashMap<>();

    private NexusStrikeFx() {
    }

    private static ResourceLocation tex(String n) {
        return new ResourceLocation(PortalGunMod.MODID, "textures/entity/" + n + ".png");
    }

    private static final class Fx {
        int type;
        Vec3 focus;
        Vec3 fwd;
        Vec3 right;
        Vec3 up;
        long start;
        int life;
        double roll;
        double tilt;
        double size;
        int dir;
        long seed;
    }

    // ================================================================== tetikleme

    /** Kilic savruldu (istemci). NexusSwordItem.onEntitySwing'den cagrilir; uzaktaki oyuncularin savurusu da gelir. */
    public static void onSwing(LivingEntity entity) {
        Level level = entity.level();
        if (!level.isClientSide || ACTIVE.size() >= MAX_ACTIVE) {
            return;
        }
        long now = level.getGameTime();
        if (isAbilitySwing(entity, now)) {
            return;
        }
        long[] last = LAST.get(entity.getId());
        if (last != null && now - last[0] < 4L) {
            return; // ayni savurus iki kez haber verilmis olabilir
        }
        int type = last == null ? level.random.nextInt(3) : (int) ((last[1] + 1 + level.random.nextInt(2)) % 3);
        if (LAST.size() > 48) {
            LAST.clear();
        }
        LAST.put(entity.getId(), new long[] {now, type});

        Vec3 eye = entity.getEyePosition();
        Vec3 look = entity.getLookAngle().normalize();
        Fx fx = new Fx();
        fx.type = type;
        fx.size = 1.0;
        Entity target = findTarget(entity, eye, look);
        if (target != null) {
            fx.focus = target.getBoundingBox().getCenter();
            fx.size = Math.max(0.85, Math.min(1.5, Math.max(target.getBbWidth(), target.getBbHeight() * 0.5)));
        } else {
            Vec3 far = eye.add(look.scale(3.4));
            BlockHitResult hit = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (hit.getType() == HitResult.Type.BLOCK) {
                fx.focus = hit.getLocation().subtract(look.scale(0.45));
            } else {
                fx.focus = eye.add(look.scale(2.7)).add(0.0, -0.2, 0.0);
            }
        }
        double gap = fx.focus.distanceTo(eye);
        if (gap < 1.8) {
            fx.focus = fx.focus.add(look.scale(1.8 - gap)); // dipteki hedefte efekt kameranin icine dusmesin
        }
        fx.fwd = look;
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        fx.right = right.normalize();
        fx.up = fx.right.cross(look).normalize();
        fx.start = now;
        fx.life = LIFE[type];
        fx.dir = level.random.nextBoolean() ? 1 : -1;
        fx.roll = Math.toRadians((18.0 + level.random.nextDouble() * 28.0) * (level.random.nextBoolean() ? 1.0 : -1.0));
        fx.tilt = Math.toRadians((level.random.nextDouble() - 0.5) * 40.0);
        fx.seed = level.random.nextLong();
        ACTIVE.add(fx);
    }

    /** Bakis dogrultusundaki en yakin canli varlik (yakin dovus menzili). */
    private static Entity findTarget(LivingEntity self, Vec3 eye, Vec3 look) {
        double reach = 4.2;
        Vec3 end = eye.add(look.scale(reach));
        AABB box = self.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        Entity best = null;
        double bestD = reach * reach;
        for (Entity e : self.level().getEntities(self, box, t -> t instanceof LivingEntity && t.isAlive() && !t.isSpectator())) {
            AABB bb = e.getBoundingBox().inflate(0.2);
            if (bb.contains(eye)) {
                return e;
            }
            java.util.Optional<Vec3> hit = bb.clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceToSqr(hit.get());
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    /** Bu savurus Z (Nexus Slash) ya da sag tik dalgasi icin mi? O zaman sol tik efekti cikmaz. */
    private static boolean isAbilitySwing(LivingEntity e, long now) {
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player) {
            if (now - SwordState.lastCastTick <= 3L) {
                return true;
            }
            if (SwordState.zLastStart >= 0L && now - SwordState.zLastStart <= SwordState.zWindup + 12L) {
                return true;
            }
        }
        if (SwordState.abilityActive(e.getId(), now)) {
            return true;
        }
        AABB box = e.getBoundingBox().inflate(2.5);
        if (!e.level().getEntitiesOfClass(NexusWaveEntity.class, box, w -> w.tickCount <= 4).isEmpty()) {
            return true;
        }
        return !e.level().getEntitiesOfClass(NexusSlashEntity.class, box, s -> s.tickCount <= 4).isEmpty();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE.clear();
        LAST.clear();
    }

    // ================================================================== cizim

    /** Tek bir render tipi icin toplanan kose verisi (x y z u v r g b a). Tipler ortak yaziciyi paylastigindan sirayla cizilir. */
    private static final class Layer {
        float[] d = new float[9 * 512];
        int n = 0;

        void add(double x, double y, double z, float u, float v, float r, float g, float b, float a) {
            if (n * 9 + 9 > d.length) {
                d = java.util.Arrays.copyOf(d, d.length * 2);
            }
            int o = n * 9;
            d[o] = (float) x;
            d[o + 1] = (float) y;
            d[o + 2] = (float) z;
            d[o + 3] = u;
            d[o + 4] = v;
            d[o + 5] = r;
            d[o + 6] = g;
            d[o + 7] = b;
            d[o + 8] = Math.max(0.0F, Math.min(1.0F, a));
            n++;
        }

        void flush(MultiBufferSource.BufferSource bs, RenderType type, Matrix4f m) {
            if (n == 0) {
                return;
            }
            VertexConsumer vc = bs.getBuffer(type);
            for (int i = 0; i < n; i++) {
                int o = i * 9;
                vc.vertex(m, d[o], d[o + 1], d[o + 2]).color(d[o + 5], d[o + 6], d[o + 7], d[o + 8]).uv(d[o + 3], d[o + 4]).endVertex();
            }
            bs.endBatch(type);
            n = 0;
        }
    }

    private static final Layer DARK = new Layer();       // koyu mor serit govdesi (yari saydam)
    private static final Layer BODY = new Layer();       // kristal parcalar (yari saydam)
    private static final Layer GLOW = new Layer();       // enerji seritleri (toplamali)
    private static final Layer SPARK = new Layer();      // kivilcim parcalari (toplamali)
    private static final Layer FLARE = new Layer();      // parlamalar (toplamali)

    private static double cx;
    private static double cy;
    private static double cz;
    private static float lx;
    private static float ly;
    private static float lz;
    private static float ux;
    private static float uy;
    private static float uz;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            ACTIVE.clear();
            return;
        }
        double now = level.getGameTime() + event.getPartialTick();
        ACTIVE.removeIf(f -> now - f.start >= f.life);
        if (ACTIVE.isEmpty()) {
            return;
        }
        Camera cam = event.getCamera();
        Vec3 cp = cam.getPosition();
        cx = cp.x;
        cy = cp.y;
        cz = cp.z;
        Vector3f left = cam.getLeftVector();
        Vector3f up = cam.getUpVector();
        lx = left.x();
        ly = left.y();
        lz = left.z();
        ux = up.x();
        uy = up.y();
        uz = up.z();

        for (Fx fx : ACTIVE) {
            double age = Math.max(0.0, now - fx.start);
            double p = Math.min(1.0, age / fx.life);
            switch (fx.type) {
                case 0 -> drawCircular(fx, p);
                case 1 -> drawCross(fx, p);
                default -> drawRing(fx, p);
            }
        }

        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        DARK.flush(bs, PortalRenderTypes.fxDark(STREAK), m);
        BODY.flush(bs, PortalRenderTypes.fxDark(SHARD), m);
        GLOW.flush(bs, PortalRenderTypes.fxAdd(STREAK), m);
        SPARK.flush(bs, PortalRenderTypes.fxAdd(SHARD), m);
        FLARE.flush(bs, PortalRenderTypes.fxAdd(FLASH), m);
    }

    // ------------------------------------------------------------------ yardimcilar

    private static double clamp01(double x) {
        return x < 0.0 ? 0.0 : (x > 1.0 ? 1.0 : x);
    }

    private static double easeOut(double x) {
        double c = clamp01(x);
        double k = 1.0 - c;
        return 1.0 - k * k * k;
    }

    private static double easeInOut(double x) {
        double c = clamp01(x);
        return c * c * (3.0 - 2.0 * c);
    }

    /** Omur sonuna dogru solma: from'a kadar 1, sonra 0'a duser. */
    private static float fade(double p, double from) {
        return p <= from ? 1.0F : (float) Math.pow(1.0 - (p - from) / (1.0 - from), 1.3);
    }

    // seridin noktalari (dunya uzayi): konum, yari genislik, alfa carpani
    private static final int MAXP = 64;
    private static final double[] PX = new double[MAXP];
    private static final double[] PY = new double[MAXP];
    private static final double[] PZ = new double[MAXP];
    private static final float[] PW0 = new float[MAXP];   // birim profil
    private static final float[] PA = new float[MAXP];
    private static final double[] SX = new double[MAXP];
    private static final double[] SY = new double[MAXP];
    private static final double[] SZ = new double[MAXP];

    /** Seridi, kameraya donuk genislikle katman verisine ekler. wScale: birim profile carpilan gercek genislik. */
    private static void ribbon(Layer layer, int n, double wScale, float r, float g, float b, float alpha) {
        for (int i = 0; i < n; i++) {
            int i0 = Math.max(i - 1, 0);
            int i1 = Math.min(i + 1, n - 1);
            double tx = PX[i1] - PX[i0], ty = PY[i1] - PY[i0], tz = PZ[i1] - PZ[i0];
            double rx = cx - PX[i], ry = cy - PY[i], rz = cz - PZ[i];
            double sx = ty * rz - tz * ry, sy = tz * rx - tx * rz, sz = tx * ry - ty * rx;
            double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (len < 1.0E-6) {
                sx = lx;
                sy = ly;
                sz = lz;
                len = 1.0;
            }
            double w = PW0[i] * wScale / len;
            SX[i] = sx * w;
            SY[i] = sy * w;
            SZ[i] = sz * w;
        }
        for (int i = 0; i < n - 1; i++) {
            float u0 = i / (float) (n - 1);
            float u1 = (i + 1) / (float) (n - 1);
            float a0 = alpha * PA[i];
            float a1 = alpha * PA[i + 1];
            layer.add(PX[i] - cx + SX[i], PY[i] - cy + SY[i], PZ[i] - cz + SZ[i], u0, 0.0F, r, g, b, a0);
            layer.add(PX[i] - cx - SX[i], PY[i] - cy - SY[i], PZ[i] - cz - SZ[i], u0, 1.0F, r, g, b, a0);
            layer.add(PX[i + 1] - cx - SX[i + 1], PY[i + 1] - cy - SY[i + 1], PZ[i + 1] - cz - SZ[i + 1], u1, 1.0F, r, g, b, a1);
            layer.add(PX[i + 1] - cx + SX[i + 1], PY[i + 1] - cy + SY[i + 1], PZ[i + 1] - cz + SZ[i + 1], u1, 0.0F, r, g, b, a1);
        }
    }

    /** Uc katmanli enerji seridi: koyu mor govde, mor parlama, beyaz cekirdek. Noktalar PX..PZ ve PW0'da hazir olmali. */
    private static void layers(int n, double w, float alpha, boolean withDark) {
        if (withDark) {
            ribbon(DARK, n, w * 1.6, 0.11F, 0.02F, 0.24F, alpha * 0.85F);
        }
        ribbon(GLOW, n, w * 1.15, 0.60F, 0.20F, 1.0F, alpha * 0.95F);
        ribbon(GLOW, n, w * 0.42, 1.0F, 0.9F, 1.0F, alpha);
    }

    /** Daire/sarmal yay: tail'den head'e dogru noktalar. Uclar sivrilir, kafa tarafi (head) hafif kalin. */
    private static int fillArc(Vec3 ctr, Vec3 p1, Vec3 p2, double r0, double r1, double aTail, double aHead, int n) {
        for (int i = 0; i < n; i++) {
            double s = i / (double) (n - 1);
            double a = aTail + (aHead - aTail) * s;
            double r = r0 + (r1 - r0) * s;
            double ca = Math.cos(a) * r;
            double sa = Math.sin(a) * r;
            PX[i] = ctr.x + p1.x * ca + p2.x * sa;
            PY[i] = ctr.y + p1.y * ca + p2.y * sa;
            PZ[i] = ctr.z + p1.z * ca + p2.z * sa;
            double prof = Math.pow(Math.sin(Math.PI * Math.pow(s, 0.78)), 0.85);
            PW0[i] = (float) prof;
            PA[i] = (float) Math.pow(prof, 0.5);
        }
        return n;
    }

    /** Hafif kavisli dogru parcasi: t0..t1 (-1..1) araligi. */
    private static int fillLine(Vec3 ctr, Vec3 dir, Vec3 perp, double half, double t0, double t1, double bow, int n) {
        for (int i = 0; i < n; i++) {
            double s = i / (double) (n - 1);
            double t = t0 + (t1 - t0) * s;
            double off = bow * (1.0 - t * t);
            PX[i] = ctr.x + dir.x * half * t + perp.x * off;
            PY[i] = ctr.y + dir.y * half * t + perp.y * off;
            PZ[i] = ctr.z + dir.z * half * t + perp.z * off;
            double prof = Math.pow(Math.sin(Math.PI * s), 0.7);
            PW0[i] = (float) prof;
            PA[i] = (float) Math.pow(prof, 0.45);
        }
        return n;
    }

    /** Sivri kristal parca: base'ten dir yonunde len uzunlugunda, wid yari genislikte. */
    private static void shard(Layer layer, Vec3 base, double dx, double dy, double dz, double len, double wid,
                              float r, float g, float b, float a) {
        double bx = base.x - cx, by = base.y - cy, bz = base.z - cz;
        double sx = dy * (-bz) - dz * (-by);
        double sy = dz * (-bx) - dx * (-bz);
        double sz = dx * (-by) - dy * (-bx);
        double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1.0E-6) {
            sx = lx;
            sy = ly;
            sz = lz;
            sl = 1.0;
        }
        sx = sx / sl * wid;
        sy = sy / sl * wid;
        sz = sz / sl * wid;
        double tx = bx + dx * len, ty = by + dy * len, tz = bz + dz * len;
        layer.add(bx - sx, by - sy, bz - sz, 0.0F, 0.0F, r, g, b, a);
        layer.add(bx + sx, by + sy, bz + sz, 1.0F, 0.0F, r, g, b, a);
        layer.add(tx + sx * 0.04, ty + sy * 0.04, tz + sz * 0.04, 1.0F, 1.0F, r, g, b, a);
        layer.add(tx - sx * 0.04, ty - sy * 0.04, tz - sz * 0.04, 0.0F, 1.0F, r, g, b, a);
    }

    /** Kameraya donuk dort uclu parlama. */
    private static void flash(Vec3 pos, double size, double rot, float r, float g, float b, float a) {
        if (a <= 0.01F) {
            return;
        }
        double c = Math.cos(rot) * size;
        double s = Math.sin(rot) * size;
        double ax = lx * c + ux * s, ay = ly * c + uy * s, az = lz * c + uz * s;
        double bx = ux * c - lx * s, by = uy * c - ly * s, bz = uz * c - lz * s;
        double px = pos.x - cx, py = pos.y - cy, pz = pos.z - cz;
        FLARE.add(px - ax - bx, py - ay - by, pz - az - bz, 0.0F, 1.0F, r, g, b, a);
        FLARE.add(px + ax - bx, py + ay - by, pz + az - bz, 1.0F, 1.0F, r, g, b, a);
        FLARE.add(px + ax + bx, py + ay + by, pz + az + bz, 1.0F, 0.0F, r, g, b, a);
        FLARE.add(px - ax + bx, py - ay + by, pz - az + bz, 0.0F, 0.0F, r, g, b, a);
    }

    /** Merkezden etrafa saçilan kucuk parlak kivilcim parcalari. */
    private static void sparks(Fx fx, Random rnd, Vec3 ctr, Vec3 p1, Vec3 p2, int count, double startP, double p,
                               double reach, double len, float alpha) {
        double q = clamp01((p - startP) / 0.65);
        for (int i = 0; i < count; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2.0;
            double depth = (rnd.nextDouble() - 0.5) * 1.1;
            double dist = (0.35 + 0.65 * rnd.nextDouble()) * reach;
            double ln = (0.5 + rnd.nextDouble()) * len;
            if (q <= 0.0) {
                continue;
            }
            Vec3 d = p1.scale(Math.cos(ang)).add(p2.scale(Math.sin(ang))).add(fx.fwd.scale(depth)).normalize();
            Vec3 pos = ctr.add(d.scale(dist * easeOut(q)));
            float a = alpha * (float) Math.pow(1.0 - q, 1.2);
            shard(SPARK, pos, d.x, d.y, d.z, ln * (1.0 - 0.6 * q), 0.045 * fx.size, 0.8F, 0.5F, 1.0F, a);
        }
    }

    // ================================================================== 0: CIRCULAR SLASH

    private static void drawCircular(Fx fx, double p) {
        Random rnd = new Random(fx.seed);
        double size = fx.size;
        double cr = Math.cos(fx.roll);
        double sr = Math.sin(fx.roll);
        Vec3 p1 = fx.right.scale(cr).add(fx.up.scale(sr));
        Vec3 p2 = fx.up.scale(cr).subtract(fx.right.scale(sr)).scale(Math.cos(fx.tilt)).add(fx.fwd.scale(Math.sin(fx.tilt)));
        Vec3 ctr = fx.focus.subtract(fx.fwd.scale(0.5 * size)).add(fx.fwd.scale(0.85 * easeOut(p)));
        double radius = 1.3 * size;
        double sweep = Math.toRadians(255.0);
        double a0 = Math.toRadians(fx.dir > 0 ? 165.0 : 15.0);
        double head = easeOut(p / 0.5);
        double tail = Math.min(easeInOut((p - 0.14) / 0.62), head * 0.97);
        float alpha = fade(p, 0.55);
        if (head - tail > 0.02) {
            double aHead = a0 + fx.dir * sweep * head;
            double aTail = a0 + fx.dir * sweep * tail;
            int n = fillArc(ctr, p1, p2, radius * 0.93, radius * 1.02, aTail, aHead, 30);
            layers(n, 0.24 * size, alpha, true);
            double aMid = aTail + (aHead - aTail) * 0.3;
            n = fillArc(ctr, p1, p2, radius * 1.18, radius * 1.18, aMid, aHead, 22);
            layers(n, 0.07 * size, alpha * 0.9F, false);
        }
        // yayin ic kenarinda sivri kristal parcalar: bas yanlarini gectikce belirir, kuyruk gecince solar
        for (int i = 0; i < 7; i++) {
            double fr = 0.14 + 0.80 * i / 6.0;
            double jit = rnd.nextDouble();
            double lenR = rnd.nextDouble();
            double g = clamp01((head - fr) / 0.16);
            if (g <= 0.0) {
                continue;
            }
            double gone = clamp01((tail - fr + 0.08) / 0.16);
            double a = a0 + fx.dir * sweep * fr;
            Vec3 radial = p1.scale(Math.cos(a)).add(p2.scale(Math.sin(a)));
            Vec3 tang = p1.scale(-Math.sin(a)).add(p2.scale(Math.cos(a)));
            Vec3 base = ctr.add(radial.scale(radius * 0.96));
            Vec3 d = radial.scale(Math.cos(0.45)).add(tang.scale(fx.dir * Math.sin(0.45)));
            double len = (0.35 + 0.55 * lenR) * size * easeOut(g);
            shard(BODY, base, d.x, d.y, d.z, len, 0.10 * size * (0.7 + 0.5 * jit), 1.0F, 1.0F, 1.0F,
                    (float) (g * (1.0 - gone)) * alpha);
        }
        sparks(fx, rnd, ctr, p1, p2, 12, 0.10, p, 2.2 * size, 0.36 * size, alpha);
        double q = clamp01((p - 0.10) / 0.40);
        if (q > 0.0 && q < 1.0) {
            float inten = (float) Math.sin(Math.PI * q);
            flash(fx.focus, size * 1.5 * (0.6 + 0.7 * q), 0.0, 0.95F, 0.8F, 1.0F, inten);
            flash(fx.focus, size * 0.9 * (0.6 + 0.7 * q), Math.PI / 4.0, 1.0F, 1.0F, 1.0F, inten * 0.8F);
        }
    }

    // ================================================================== 1: CROSS SLASH

    private static void drawCross(Fx fx, double p) {
        Random rnd = new Random(fx.seed);
        double size = fx.size;
        double cr = Math.cos(fx.roll * 0.6);
        double sr = Math.sin(fx.roll * 0.6);
        Vec3 p1 = fx.right.scale(cr).add(fx.up.scale(sr));
        Vec3 p2 = fx.up.scale(cr).subtract(fx.right.scale(sr));
        Vec3 ctr = fx.focus.subtract(fx.fwd.scale(0.3 * size));
        double half = 1.9 * size;
        float alpha = fade(p, 0.6);
        for (int k = 0; k < 2; k++) {
            double th = (k == 0 ? 0.58 : -0.58) * (fx.dir > 0 ? 1.0 : -1.0);
            Vec3 dir = p1.scale(Math.cos(th)).add(p2.scale(Math.sin(th)));
            Vec3 perp = p1.scale(-Math.sin(th)).add(p2.scale(Math.cos(th)));
            double delay = k * 0.10;
            double head = -1.0 + 2.0 * easeOut((p - delay) / 0.26);
            double tail = -1.0 + 2.0 * easeInOut((p - delay - 0.18) / 0.6);
            if (head - tail < 0.03) {
                continue;
            }
            int n = fillLine(ctr, dir, perp, half, Math.min(tail, head - 0.03), head, 0.12 * size * (k == 0 ? 1.0 : -1.0), 18);
            layers(n, 0.085 * size, alpha, true);
        }
        // carpisma noktasindan yayilan koyu kristal parcalar
        double g = easeOut((p - 0.16) / 0.14);
        for (int i = 0; i < 11; i++) {
            double ang = (i / 11.0 + (rnd.nextDouble() - 0.5) * 0.08) * Math.PI * 2.0;
            double depth = (rnd.nextDouble() - 0.5) * 0.7;
            double lenR = 0.7 + rnd.nextDouble() * 0.8;
            double wR = 0.7 + rnd.nextDouble() * 0.6;
            if (g <= 0.0) {
                continue;
            }
            Vec3 d = p1.scale(Math.cos(ang)).add(p2.scale(Math.sin(ang))).add(fx.fwd.scale(depth)).normalize();
            Vec3 base = ctr.add(d.scale(0.12 * size));
            shard(BODY, base, d.x, d.y, d.z, lenR * size * g, 0.11 * size * wR, 1.0F, 1.0F, 1.0F, (float) g * fade(p, 0.55));
        }
        sparks(fx, rnd, ctr, p1, p2, 16, 0.14, p, 2.4 * size, 0.38 * size, alpha);
        double q = clamp01((p - 0.10) / 0.40);
        if (q > 0.0 && q < 1.0) {
            float inten = (float) Math.sin(Math.PI * q);
            flash(ctr, size * 2.4 * (0.5 + 0.7 * q), 0.0, 0.95F, 0.8F, 1.0F, inten);
            flash(ctr, size * 1.5 * (0.5 + 0.7 * q), Math.PI / 4.0, 1.0F, 1.0F, 1.0F, inten * 0.9F);
        }
    }

    // ================================================================== 2: ENERGY RING

    private static void drawRing(Fx fx, double p) {
        Random rnd = new Random(fx.seed);
        double size = fx.size;
        Vec3 hf = new Vec3(fx.fwd.x, 0.0, fx.fwd.z);
        hf = hf.lengthSqr() < 1.0E-4 ? fx.up : hf.normalize();
        Vec3 hr = hf.cross(new Vec3(0.0, 1.0, 0.0));
        hr = hr.lengthSqr() < 1.0E-4 ? fx.right : hr.normalize();
        double tilt = 0.18 * fx.dir;
        Vec3 p1 = hr;
        Vec3 p2 = hf.scale(Math.cos(tilt)).add(new Vec3(0.0, Math.sin(tilt), 0.0));
        Vec3 ctr = fx.focus.add(0.0, -0.1 * size, 0.0);
        float alpha = fade(p, 0.55);

        // iki ters donen sarmal halka
        for (int k = 0; k < 2; k++) {
            double delay = k * 0.08;
            double pk = clamp01((p - delay) / (1.0 - delay));
            double rMax = (k == 0 ? 1.55 : 1.1) * size;
            double rad = (0.35 * size) + (rMax - 0.35 * size) * easeOut(pk / 0.7);
            int dir = k == 0 ? fx.dir : -fx.dir;
            double ha = dir * Math.PI * 2.0 * 1.4 * easeOut(pk / 0.62) + k * 1.3;
            double win = Math.toRadians(310.0) * (pk < 0.62 ? 1.0 : 1.0 - clamp01((pk - 0.62) / 0.38));
            double grown = Math.min(win, Math.abs(ha - k * 1.3));
            if (grown < 0.2) {
                continue;
            }
            double aTail = ha - dir * grown;
            int n = fillArc(ctr, p1, p2, rad, rad, aTail, ha, 34);
            layers(n, (k == 0 ? 0.11 : 0.075) * size * (1.0 - 0.4 * pk), alpha, true);
        }
        // dis halkanin kenarinda sivri kristal parcalar
        double rA = (0.35 * size) + (1.55 * size - 0.35 * size) * easeOut(p / 0.7);
        double grow = easeOut((p - 0.12) / 0.2);
        for (int i = 0; i < 12; i++) {
            double ang = (i / 12.0) * Math.PI * 2.0 + (rnd.nextDouble() - 0.5) * 0.25;
            double lenR = 0.45 + rnd.nextDouble() * 0.4;
            double wR = 0.7 + rnd.nextDouble() * 0.5;
            if (grow <= 0.0) {
                continue;
            }
            Vec3 radial = p1.scale(Math.cos(ang)).add(p2.scale(Math.sin(ang)));
            Vec3 base = ctr.add(radial.scale(rA * 0.98));
            Vec3 d = radial.scale(0.57).add(new Vec3(0.0, 0.82, 0.0)).normalize();
            shard(BODY, base, d.x, d.y, d.z, lenR * size * grow, 0.10 * size * wR, 1.0F, 1.0F, 1.0F, (float) grow * fade(p, 0.6));
        }
        // merkezde yukari yukselen isik sutunlari + koyu sivri parcalar
        double col = easeOut(p / 0.25);
        float colAlpha = fade(p, 0.35);
        for (int i = 0; i < 5; i++) {
            double ox = (rnd.nextDouble() - 0.5) * 0.5 * size;
            double oz = (rnd.nextDouble() - 0.5) * 0.5 * size;
            double h = (1.4 + rnd.nextDouble() * 1.2) * size * col;
            for (int j = 0; j < 8; j++) {
                double s = j / 7.0;
                PX[j] = ctr.x + ox;
                PY[j] = ctr.y - 0.2 * size + h * s;
                PZ[j] = ctr.z + oz;
                double prof = Math.pow(Math.sin(Math.PI * Math.pow(s, 0.6)), 0.8);
                PW0[j] = (float) prof;
                PA[j] = (float) Math.pow(prof, 0.5);
            }
            layers(8, 0.04 * size, colAlpha, false);
        }
        double g2 = easeOut((p - 0.08) / 0.16);
        for (int i = 0; i < 6; i++) {
            double ang = (rnd.nextDouble() - 0.5) * 1.3;
            double lenR = 0.8 + rnd.nextDouble() * 0.6;
            if (g2 <= 0.0) {
                continue;
            }
            Vec3 d = new Vec3(Math.sin(ang) * hr.x, Math.cos(ang), Math.sin(ang) * hr.z).normalize();
            shard(BODY, ctr.add(0.0, -0.15 * size, 0.0), d.x, d.y, d.z, lenR * size * g2, 0.10 * size, 1.0F, 1.0F, 1.0F,
                    (float) g2 * fade(p, 0.5));
        }
        sparks(fx, rnd, ctr, p1, p2, 18, 0.08, p, 2.3 * size, 0.36 * size, alpha);
        double q = clamp01((p - 0.04) / 0.38);
        if (q > 0.0 && q < 1.0) {
            float inten = (float) Math.sin(Math.PI * q);
            flash(ctr, size * 2.0 * (0.5 + 0.8 * q), 0.0, 0.95F, 0.8F, 1.0F, inten);
            flash(ctr, size * 1.2 * (0.5 + 0.8 * q), Math.PI / 4.0, 1.0F, 1.0F, 1.0F, inten * 0.9F);
        }
    }
}
