package com.portalgun;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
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
 * Efektin turu, odagi ve (Energy Ring icin) hedefi arayan parcalarin plani sunucudan gelir (StrikeFxPacket; kombo
 * mantigi ve hasar NexusCombo'da). Z (Nexus Slash) ve sag tik savurmalari kombo disindadir.
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class NexusStrikeFx {
    private static final ResourceLocation STREAK = tex("fx_streak");
    private static final ResourceLocation SHARD = tex("fx_shard");
    private static final ResourceLocation FLASH = tex("fx_flash");
    static final ResourceLocation HEX_FILL = tex("fx_hex_fill");
    static final ResourceLocation HEX_LINE = tex("fx_hex_line");
    static final ResourceLocation CRACK_TEX = tex("nexus_crack");

    private static final int MAX_ACTIVE = 12;
    private static final int[] LIFE = {10, 12, 14};
    private static final List<Fx> ACTIVE = new ArrayList<>();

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
        Vec3 rp1;
        Vec3 rp2;
        Vec3 rctr;
        List<Seeker> seekers = new ArrayList<>();
    }

    /** Energy Ring'den ayrilip hedefe giden kucuk kristal parca (yalnizca gorsel; hasar NexusCombo'da). */
    private static final class Seeker {
        int targetId;
        int delay;
        int flight;
        int spike;
        int kind;
        double side;
        double lift;
        Vec3 out;
        double sx;
        double sy;
        double sz;
        double tx;
        double ty;
        double tz;
        double gx;
        double gy;
        double gz;
        double jx;
        double jy;
        double jz;
    }

    private static final int IMPACT_TICKS = 7;

    // ================================================================== baslatma (sunucudan gelen paket)

    /** Sunucu bir sol tik efekti bildirdi: tur, odak noktasi ve (Ring icin) hedefi arayan parcalarin plani. */
    public static void spawn(StrikeFxPacket m) {
        Level level = Minecraft.getInstance().level;
        if (level == null || ACTIVE.size() >= MAX_ACTIVE) {
            return;
        }
        Vec3 look = new Vec3(m.lx, m.ly, m.lz);
        if (look.lengthSqr() < 1.0E-6) {
            return;
        }
        look = look.normalize();
        Fx fx = new Fx();
        fx.type = Math.max(0, Math.min(2, m.type));
        fx.focus = new Vec3(m.fx, m.fy, m.fz);
        fx.size = Math.max(0.5, Math.min(2.0, m.size));
        fx.fwd = look;
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        fx.right = right.normalize();
        fx.up = fx.right.cross(look).normalize();
        fx.start = level.getGameTime();
        fx.life = LIFE[fx.type];
        Random r = new Random(m.seed);
        fx.dir = r.nextBoolean() ? 1 : -1;
        fx.roll = Math.toRadians((18.0 + r.nextDouble() * 28.0) * (r.nextBoolean() ? 1.0 : -1.0));
        fx.tilt = Math.toRadians((r.nextDouble() - 0.5) * 40.0);
        fx.seed = m.seed;
        if (fx.type == 2) {
            ringFrame(fx);
            if (!m.shards.isEmpty()) {
                buildSeekers(fx, m);
            }
        }
        ACTIVE.add(fx);
    }

    /** Energy Ring'in yataya yakin, hafif egik duzlemi ve merkezi. */
    private static void ringFrame(Fx fx) {
        Vec3 hf = new Vec3(fx.fwd.x, 0.0, fx.fwd.z);
        hf = hf.lengthSqr() < 1.0E-4 ? fx.up : hf.normalize();
        Vec3 hr = hf.cross(new Vec3(0.0, 1.0, 0.0));
        hr = hr.lengthSqr() < 1.0E-4 ? fx.right : hr.normalize();
        double tilt = 0.18 * fx.dir;
        fx.rp1 = hr;
        fx.rp2 = hf.scale(Math.cos(tilt)).add(new Vec3(0.0, Math.sin(tilt), 0.0));
        fx.rctr = fx.focus.add(0.0, -0.1 * fx.size, 0.0);
    }

    /**
     * Hedefi arayan parcalari kurar: her parca halkanin kenarindaki bir sivri parcadan (12 taneden biri) ayrilir;
     * sunucunun verdigi gecikme ve ucus suresine gore hedefe gider. Sunucu hasari ayni varis tikinde uygular.
     */
    private static void buildSeekers(Fx fx, StrikeFxPacket m) {
        int n = m.shards.size();
        double[] jit = new double[12];
        Random pre = new Random(fx.seed);
        for (int i = 0; i < 12; i++) {   // drawRing'deki sivri parca sapmalariyla ayni sira
            jit[i] = pre.nextDouble();
            pre.nextDouble();
            pre.nextDouble();
        }
        Random sr = new Random(fx.seed ^ 0x2545F4914F6CDD1DL);
        int maxEnd = 0;
        for (int j = 0; j < n; j++) {
            StrikeFxPacket.Shard sh = m.shards.get(j);
            Seeker s = new Seeker();
            s.targetId = sh.targetId;
            s.delay = sh.delay;
            s.flight = Math.max(1, sh.flight);
            s.spike = Math.min(11, (j * 12) / n);
            double ang = (s.spike / 12.0) * Math.PI * 2.0 + (jit[s.spike] - 0.5) * 0.25;
            double pr = Math.min(1.0, s.delay / (double) LIFE[2]);
            double rad = (0.35 + (1.55 - 0.35) * easeOut(pr / 0.7)) * fx.size;
            Vec3 radial = fx.rp1.scale(Math.cos(ang)).add(fx.rp2.scale(Math.sin(ang)));
            s.out = radial;
            Vec3 base = fx.rctr.add(radial.scale(rad * 0.98));
            s.sx = base.x;
            s.sy = base.y;
            s.sz = base.z;
            s.side = (j % 2 == 0 ? 1.0 : -1.0) * (0.45 + 0.55 * sr.nextDouble());
            s.lift = sr.nextDouble();
            s.kind = j % 3;
            s.jx = (sr.nextDouble() - 0.5) * 0.35;
            s.jy = (sr.nextDouble() - 0.5) * 0.5;
            s.jz = (sr.nextDouble() - 0.5) * 0.35;
            if (sh.targetId >= 0) {
                s.gx = sh.tx + s.jx;
                s.gy = sh.ty + s.jy;
                s.gz = sh.tz + s.jz;
            } else {   // hedef yok: parca disa dogru yukselip dagilir
                s.gx = base.x + radial.x * 2.6 * fx.size;
                s.gy = base.y + 1.3;
                s.gz = base.z + radial.z * 2.6 * fx.size;
            }
            s.tx = s.gx;
            s.ty = s.gy;
            s.tz = s.gz;
            fx.seekers.add(s);
            maxEnd = Math.max(maxEnd, s.delay + s.flight);
        }
        fx.life = Math.max(LIFE[2], maxEnd + IMPACT_TICKS + 1);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE.clear();
    }

    // ================================================================== cizim

    /** Tek bir render tipi icin toplanan kose verisi (x y z u v r g b a). Tipler ortak yaziciyi paylastigindan sirayla cizilir. */
    static final class Layer {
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

    // Ortak cizim katmanlari: NexusShieldFx ve NexusSlashFx de ayni gecis icinde bunlari kullanir
    static final Layer DARK = new Layer();       // koyu mor serit govdesi (yari saydam)
    static final Layer BODY = new Layer();       // kristal parcalar (yari saydam)
    static final Layer GLOW = new Layer();       // enerji seritleri (toplamali)
    static final Layer SPARK = new Layer();      // kivilcim parcalari (toplamali)
    static final Layer FLARE = new Layer();      // parlamalar (toplamali)
    static final Layer HEXD = new Layer();       // kalkan altigen hucre dolgusu (yari saydam)
    static final Layer HEXL = new Layer();       // kalkan altigen cizgileri (toplamali)
    static final Layer CRACK = new Layer();      // Z carpma catlak dokusu (toplamali)

    static double cx;
    static double cy;
    static double cz;
    static float lx;
    static float ly;
    static float lz;
    static float ux;
    static float uy;
    static float uz;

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
            double p = Math.min(1.0, age / LIFE[fx.type]);   // halka animasyonu parcalar uzasa da ayni hizda akar
            switch (fx.type) {
                case 0 -> drawCircular(fx, p);
                case 1 -> drawCross(fx, p);
                default -> drawRing(fx, p, age);
            }
        }

        // Boyutsal Kalkan ve Nexus Slash (Z) ayni gecis ve ayni katmanlarla cizilir
        float partial = (float) event.getPartialTick();
        NexusShieldFx.draw(mc.level, now, partial);
        NexusSlashFx.draw(mc.level, now, partial);

        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        DARK.flush(bs, PortalRenderTypes.fxDark(STREAK), m);
        BODY.flush(bs, PortalRenderTypes.fxDark(SHARD), m);
        HEXD.flush(bs, PortalRenderTypes.fxDark(HEX_FILL), m);
        GLOW.flush(bs, PortalRenderTypes.fxAdd(STREAK), m);
        HEXL.flush(bs, PortalRenderTypes.fxAdd(HEX_LINE), m);
        CRACK.flush(bs, PortalRenderTypes.fxAdd(CRACK_TEX), m);
        SPARK.flush(bs, PortalRenderTypes.fxAdd(SHARD), m);
        FLARE.flush(bs, PortalRenderTypes.fxAdd(FLASH), m);
    }

    // ------------------------------------------------------------------ yardimcilar

    static double clamp01(double x) {
        return x < 0.0 ? 0.0 : (x > 1.0 ? 1.0 : x);
    }

    static double easeOut(double x) {
        double c = clamp01(x);
        double k = 1.0 - c;
        return 1.0 - k * k * k;
    }

    static double easeInOut(double x) {
        double c = clamp01(x);
        return c * c * (3.0 - 2.0 * c);
    }

    /** Omur sonuna dogru solma: from'a kadar 1, sonra 0'a duser. */
    static float fade(double p, double from) {
        return p <= from ? 1.0F : (float) Math.pow(1.0 - (p - from) / (1.0 - from), 1.3);
    }

    // seridin noktalari (dunya uzayi): konum, yari genislik, alfa carpani
    static final int MAXP = 64;
    static final double[] PX = new double[MAXP];
    static final double[] PY = new double[MAXP];
    static final double[] PZ = new double[MAXP];
    static final float[] PW0 = new float[MAXP];   // birim profil
    static final float[] PA = new float[MAXP];
    private static final double[] SX = new double[MAXP];
    private static final double[] SY = new double[MAXP];
    private static final double[] SZ = new double[MAXP];

    /** Seridi, kameraya donuk genislikle katman verisine ekler. wScale: birim profile carpilan gercek genislik. */
    static void ribbon(Layer layer, int n, double wScale, float r, float g, float b, float alpha) {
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
    static void layers(int n, double w, float alpha, boolean withDark) {
        if (withDark) {
            ribbon(DARK, n, w * 1.6, 0.11F, 0.02F, 0.24F, alpha * 0.85F);
        }
        ribbon(GLOW, n, w * 1.15, 0.60F, 0.20F, 1.0F, alpha * 0.95F);
        ribbon(GLOW, n, w * 0.42, 1.0F, 0.9F, 1.0F, alpha);
    }

    /** Daire/sarmal yay: tail'den head'e dogru noktalar. Uclar sivrilir, kafa tarafi (head) hafif kalin. */
    static int fillArc(Vec3 ctr, Vec3 p1, Vec3 p2, double r0, double r1, double aTail, double aHead, int n) {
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
    static int fillLine(Vec3 ctr, Vec3 dir, Vec3 perp, double half, double t0, double t1, double bow, int n) {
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
    static void shard(Layer layer, Vec3 base, double dx, double dy, double dz, double len, double wid,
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
    static void flash(Vec3 pos, double size, double rot, float r, float g, float b, float a) {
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

    private static void drawRing(Fx fx, double p, double age) {
        Random rnd = new Random(fx.seed);
        double size = fx.size;
        Vec3 hr = fx.rp1;
        Vec3 p1 = fx.rp1;
        Vec3 p2 = fx.rp2;
        Vec3 ctr = fx.rctr;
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
        // dis halkanin kenarinda sivri kristal parcalar (hedefi arayan parcalar kendi sivrisinden ayrilir)
        double rA = (0.35 * size) + (1.55 * size - 0.35 * size) * easeOut(p / 0.7);
        double grow = easeOut((p - 0.12) / 0.2);
        for (int i = 0; i < 12; i++) {
            double ang = (i / 12.0) * Math.PI * 2.0 + (rnd.nextDouble() - 0.5) * 0.25;
            double lenR = 0.45 + rnd.nextDouble() * 0.4;
            double wR = 0.7 + rnd.nextDouble() * 0.5;
            float hide = 1.0F;
            for (Seeker s : fx.seekers) {
                if (s.spike == i) {
                    hide = Math.min(hide, (float) (1.0 - clamp01((age - (s.delay - 0.3)) / 1.0)));
                }
            }
            if (grow <= 0.0 || hide <= 0.0F) {
                continue;
            }
            Vec3 radial = p1.scale(Math.cos(ang)).add(p2.scale(Math.sin(ang)));
            Vec3 base = ctr.add(radial.scale(rA * 0.98));
            Vec3 d = radial.scale(0.57).add(new Vec3(0.0, 0.82, 0.0)).normalize();
            shard(BODY, base, d.x, d.y, d.z, lenR * size * grow, 0.10 * size * wR, 1.0F, 1.0F, 1.0F,
                    (float) grow * fade(p, 0.6) * hide);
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
        if (!fx.seekers.isEmpty()) {
            drawSeekers(fx, age);
        }
    }

    // ================================================================== hedefi arayan parcalar

    private static final double[] B0 = new double[3];
    private static final double[] B1 = new double[3];
    private static final double[] B2 = new double[3];
    private static final double[] B3 = new double[3];

    private static void bez(double t, double[] out) {
        double u = 1.0 - t;
        double a = u * u * u;
        double b = 3.0 * u * u * t;
        double c = 3.0 * u * t * t;
        double d = t * t * t;
        for (int i = 0; i < 3; i++) {
            out[i] = a * B0[i] + b * B1[i] + c * B2[i] + d * B3[i];
        }
    }

    static double smooth(double x) {
        double c = clamp01(x);
        return c * c * (3.0 - 2.0 * c);
    }

    private static void drawSeekers(Fx fx, double age) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (Seeker s : fx.seekers) {
            if (s.targetId >= 0) {
                Entity e = level.getEntity(s.targetId);
                if (e != null && e.isAlive()) {
                    Vec3 c = e.getBoundingBox().getCenter();
                    s.gx = c.x + s.jx * Math.max(0.6, e.getBbWidth());
                    s.gy = c.y + s.jy * e.getBbHeight() * 0.6;
                    s.gz = c.z + s.jz * Math.max(0.6, e.getBbWidth());
                }
                // hedef sicrasa bile parca ani yon degistirmesin: yumusak takip
                s.tx += (s.gx - s.tx) * 0.35;
                s.ty += (s.gy - s.ty) * 0.35;
                s.tz += (s.gz - s.tz) * 0.35;
            }
            double u = (age - s.delay) / s.flight;
            if (u < 0.0) {
                continue;
            }
            if (u < 1.0) {
                flightShard(fx, s, age, u);
            } else {
                impact(fx, s, age - s.delay - s.flight);
            }
        }
    }

    /** Uctaki parca: halkadan disa-yukari cikip hedefe yanal bir yayla yaklasan kavisli yol, arkasinda iz. */
    private static void flightShard(Fx fx, Seeker s, double age, double u) {
        double sc = 0.85 + 0.15 * fx.size;
        double px = -s.out.z;
        double pz = s.out.x;
        double pl = Math.sqrt(px * px + pz * pz);
        if (pl < 1.0E-6) {
            px = 1.0;
            pz = 0.0;
            pl = 1.0;
        }
        px /= pl;
        pz /= pl;
        B0[0] = s.sx;
        B0[1] = s.sy;
        B0[2] = s.sz;
        B1[0] = s.sx + s.out.x * 0.8 * fx.size + px * s.side * 0.9;
        B1[1] = s.sy + s.out.y * 0.8 * fx.size + 0.5 + 0.5 * s.lift;
        B1[2] = s.sz + s.out.z * 0.8 * fx.size + pz * s.side * 0.9;
        double dx = s.tx - s.sx;
        double dy = s.ty - s.sy;
        double dz = s.tz - s.sz;
        B2[0] = s.tx - dx * 0.30 - px * s.side * 0.6;
        B2[1] = s.ty - dy * 0.30 + 0.35 * s.lift;
        B2[2] = s.tz - dz * 0.30 - pz * s.side * 0.6;
        B3[0] = s.tx;
        B3[1] = s.ty;
        B3[2] = s.tz;

        double fadeIn = clamp01(age - s.delay);
        float a = (float) (fadeIn * (s.targetId >= 0 ? 1.0 : 1.0 - u * u));
        double[] pt = new double[3];
        int n = 7;
        for (int k = 0; k < n; k++) {
            double tu = clamp01((age - 0.5 * k - s.delay) / s.flight);
            bez(smooth(tu), pt);
            PX[k] = pt[0];
            PY[k] = pt[1];
            PZ[k] = pt[2];
            double f = 1.0 - k / (double) (n - 1);
            PW0[k] = (float) Math.pow(f, 0.9);
            PA[k] = (float) Math.pow(f, 0.7);
        }
        double w = 0.06 * sc;
        switch (s.kind) {
            case 0 -> {
                ribbon(GLOW, n, w * 1.1, 0.60F, 0.20F, 1.0F, a * 0.9F);
                ribbon(GLOW, n, w * 0.4, 1.0F, 0.9F, 1.0F, a);
            }
            case 1 -> {
                ribbon(GLOW, n, w, 0.95F, 0.85F, 1.0F, a * 0.95F);
                ribbon(GLOW, n, w * 0.35, 1.0F, 1.0F, 1.0F, a);
            }
            default -> {
                ribbon(DARK, n, w * 1.5, 0.11F, 0.02F, 0.24F, a * 0.9F);
                ribbon(GLOW, n, w * 0.5, 0.55F, 0.20F, 0.95F, a * 0.8F);
            }
        }
        // govde: hareket yonune bakan kucuk kristal
        bez(smooth(u), pt);
        Vec3 head = new Vec3(pt[0], pt[1], pt[2]);
        double[] nx = new double[3];
        double[] pv = new double[3];
        bez(smooth(Math.min(1.0, u + 0.04)), nx);
        bez(smooth(Math.max(0.0, u - 0.04)), pv);
        Vec3 d = new Vec3(nx[0] - pv[0], nx[1] - pv[1], nx[2] - pv[2]);
        d = d.lengthSqr() < 1.0E-9 ? s.out : d.normalize();
        double len = 0.36 * sc;
        double wid = 0.075 * sc;
        Vec3 base = head.subtract(d.scale(len * 0.85));
        switch (s.kind) {
            case 0 -> shard(SPARK, base, d.x, d.y, d.z, len, wid, 0.75F, 0.40F, 1.0F, a);
            case 1 -> shard(SPARK, base, d.x, d.y, d.z, len, wid, 1.0F, 0.95F, 1.0F, a);
            default -> shard(BODY, base, d.x, d.y, d.z, len, wid * 1.1, 1.0F, 1.0F, 1.0F, a);
        }
        flash(head, 0.2 * sc, u * 6.0, s.kind == 1 ? 1.0F : 0.8F, s.kind == 1 ? 0.95F : 0.55F, 1.0F, a * 0.7F);
    }

    /** Parca hedefe ulasti: kisa, kucuk ama belirgin enerji carpmasi (parlama, halka, capraz kesikler, kivilcimlar). */
    private static void impact(Fx fx, Seeker s, double t) {
        if (s.targetId < 0 || t < 0.0 || t >= IMPACT_TICKS) {
            return;
        }
        double q = t / IMPACT_TICKS;
        double sc = 0.85 + 0.15 * fx.size;
        Vec3 c = new Vec3(s.tx, s.ty, s.tz);
        Vec3 lv = new Vec3(lx, ly, lz);
        Vec3 uv = new Vec3(ux, uy, uz);
        float fa = (float) Math.pow(1.0 - q, 1.2);
        flash(c, 0.95 * sc * (0.45 + 0.9 * easeOut(q * 2.0)), 0.0, 1.0F, 0.85F, 1.0F, fa);
        flash(c, 0.55 * sc * (0.5 + 0.8 * easeOut(q * 2.0)), Math.PI / 4.0, 1.0F, 1.0F, 1.0F, fa * 0.9F);
        double r = (0.12 + 0.62 * easeOut(q)) * sc;
        int n = fillArc(c, lv, uv, r, r, 0.0, Math.PI * 2.0, 18);
        layers(n, (0.012 + 0.04 * (1.0 - q)) * sc, fa, false);
        double phi = s.side * 0.9 + 0.4;
        for (int k = 0; k < 2; k++) {
            double a = phi + k * 1.25;
            Vec3 d = lv.scale(Math.cos(a)).add(uv.scale(Math.sin(a)));
            Vec3 pp = lv.scale(-Math.sin(a)).add(uv.scale(Math.cos(a)));
            int m = fillLine(c, d, pp, 0.6 * sc * (0.55 + 0.6 * easeOut(q * 1.6)), -1.0, 1.0, 0.0, 10);
            layers(m, (0.008 + 0.026 * (1.0 - q)) * sc, fa, false);
        }
        for (int i = 0; i < 6; i++) {
            double a = i * (Math.PI / 3.0) + s.side * 0.8;
            Vec3 d = lv.scale(Math.cos(a)).add(uv.scale(Math.sin(a)));
            Vec3 pos = c.add(d.scale((0.18 + 0.55 * easeOut(q)) * sc));
            boolean white = i % 2 == 0;
            shard(SPARK, pos, d.x, d.y, d.z, 0.22 * sc * (1.0 - 0.5 * q), 0.035 * sc, white ? 1.0F : 0.7F,
                    white ? 0.95F : 0.35F, 1.0F, fa);
        }
    }
}
