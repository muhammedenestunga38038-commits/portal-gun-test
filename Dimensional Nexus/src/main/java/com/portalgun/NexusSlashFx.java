package com.portalgun;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Z - Nexus Slash gorunumu (istemci; vanilla parcacik YOK). NexusStrikeFx ile ayni dunya gecisinde ve ayni
 * serit / kristal parca / parlama katmanlariyla cizilir. Hasar, hiz, menzil ve carpisma mantigi sunucuda ve degismedi.
 *
 * UCUS: uc katli genis boyutsal yay (koyu govde + mor isima + beyaz cekirdek), onunde dikey yarik, arkada izler
 * (hayalet yaylar), kanat uclarindan uzayan seritler, arkaya akan kristal parcalar; fırlatma aninda genisleyen halka ve parlama.
 * Yolundaki canlilarda kisa capraz kesik parlamasi.
 * CARPISMA (yer/duvar): yuzeye yayilan catlak dokusu, buyuyen parlak catlak aglari ve dallar, genisleyen sok halkalari,
 * yuzeyden firlayan koyu kristal parcalar, isik sutunlari, savrulan enkaz, anime tarzi dis cizgiler, buyuk parlama ve
 * yakindaki oyuncu icin kisa kamera titremesi. Gorsel omru entity'den uzundur (catlaklar ~2.3 sn solar).
 */
public final class NexusSlashFx {
    private static final int IMPACT_LIFE = 46;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    private static final class Impact {
        Vec3 pos;
        Direction face;
        double start;
        long seed;
    }

    private static final class Glint {
        Vec3 pos;
        double start;
        double tilt;
    }

    private static final Map<Integer, Impact> IMPACTS = new HashMap<>();
    private static final Map<Integer, java.util.Set<Integer>> GLINTED = new HashMap<>();
    private static final List<Glint> GLINTS = new ArrayList<>();

    private NexusSlashFx() {
    }

    static void draw(ClientLevel level, double now, float partial) {
        if (IMPACTS.isEmpty() && GLINTS.isEmpty() && !anySlash(level)) {
            return;
        }
        java.util.Set<Integer> present = new java.util.HashSet<>();
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof NexusSlashEntity s)) {
                continue;
            }
            present.add(s.getId());
            if (s.getPhase() == 0) {
                flight(level, s, now, partial);
            } else if (!IMPACTS.containsKey(s.getId())) {
                Impact im = new Impact();
                im.pos = s.position();
                im.face = s.getFace();
                im.start = s.getPhaseStart();
                im.seed = s.getId() * 7919L + 13L;
                IMPACTS.put(s.getId(), im);
                GLINTED.remove(s.getId());
            }
        }
        GLINTED.keySet().retainAll(present);
        Iterator<Map.Entry<Integer, Impact>> it = IMPACTS.entrySet().iterator();
        while (it.hasNext()) {
            Impact im = it.next().getValue();
            double age = Math.max(0.0, now - im.start);
            if (age > IMPACT_LIFE) {
                it.remove();
                continue;
            }
            drawImpact(im, age);
        }
        Iterator<Glint> gi = GLINTS.iterator();
        while (gi.hasNext()) {
            Glint g = gi.next();
            double age = now - g.start;
            if (age > 9.0) {
                gi.remove();
                continue;
            }
            drawGlint(g, age);
        }
    }

    private static boolean anySlash(ClientLevel level) {
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof NexusSlashEntity) {
                return true;
            }
        }
        return false;
    }

    // ================================================================== yardimcilar

    private static void crackQuad(Vec3 c, Vec3 t1, Vec3 t2, Vec3 n, double half, double rot, float alpha) {
        if (half < 0.02 || alpha <= 0.01F) {
            return;
        }
        double cs = Math.cos(rot);
        double sn = Math.sin(rot);
        Vec3 a1 = t1.scale(cs).add(t2.scale(sn)).scale(half);
        Vec3 a2 = t2.scale(cs).subtract(t1.scale(sn)).scale(half);
        Vec3 base = c.add(n.scale(0.035));
        quad(NexusStrikeFx.CRACK, base.subtract(a1).subtract(a2), base.add(a1).subtract(a2), base.add(a1).add(a2), base.subtract(a1).add(a2), alpha);
    }

    private static void quad(NexusStrikeFx.Layer layer, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float a) {
        double cx = NexusStrikeFx.cx;
        double cy = NexusStrikeFx.cy;
        double cz = NexusStrikeFx.cz;
        layer.add(p0.x - cx, p0.y - cy, p0.z - cz, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, a);
        layer.add(p1.x - cx, p1.y - cy, p1.z - cz, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, a);
        layer.add(p2.x - cx, p2.y - cy, p2.z - cz, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, a);
        layer.add(p3.x - cx, p3.y - cy, p3.z - cz, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, a);
    }

    /** Duzgun tam halka (yuzey duzleminde): esit genislik, hafif nefes. */
    private static int ringPoints(Vec3 c, Vec3 p1, Vec3 p2, double r, int n, double wobble) {
        for (int i = 0; i < n; i++) {
            double th = Math.PI * 2.0 * i / (n - 1);
            double rr = r * (1.0 + wobble * Math.sin(th * 7.0));
            NexusStrikeFx.PX[i] = c.x + p1.x * Math.cos(th) * rr + p2.x * Math.sin(th) * rr;
            NexusStrikeFx.PY[i] = c.y + p1.y * Math.cos(th) * rr + p2.y * Math.sin(th) * rr;
            NexusStrikeFx.PZ[i] = c.z + p1.z * Math.cos(th) * rr + p2.z * Math.sin(th) * rr;
            NexusStrikeFx.PW0[i] = 1.0F;
            NexusStrikeFx.PA[i] = 1.0F;
        }
        return n;
    }

    // ================================================================== UCUS

    private static void arcPoints(Vec3 pos, Vec3 fwd, Vec3 right, double rr, double alpha, int n, double yOff) {
        for (int i = 0; i < n; i++) {
            double s = i / (double) (n - 1);
            double a = -alpha + 2.0 * alpha * s;
            double fo = rr * Math.cos(a) - rr;
            double ro = rr * Math.sin(a);
            NexusStrikeFx.PX[i] = pos.x + fwd.x * fo + right.x * ro;
            NexusStrikeFx.PY[i] = pos.y + yOff;
            NexusStrikeFx.PZ[i] = pos.z + fwd.z * fo + right.z * ro;
            double prof = Math.pow(Math.sin(Math.PI * s), 0.75);
            NexusStrikeFx.PW0[i] = (float) prof;
            NexusStrikeFx.PA[i] = (float) Math.pow(prof, 0.5);
        }
    }

    private static void flight(ClientLevel level, NexusSlashEntity s, double now, float partial) {
        Vec3 vel = s.getDeltaMovement();
        Vec3 fwd = new Vec3(vel.x, 0.0, vel.z);
        if (fwd.lengthSqr() < 1.0E-4) {
            return;
        }
        fwd = fwd.normalize();
        Vec3 right = fwd.cross(UP).normalize();
        Vec3 pos = new Vec3(Mth.lerp(partial, s.xo, s.getX()), Mth.lerp(partial, s.yo, s.getY()), Mth.lerp(partial, s.zo, s.getZ()));
        double age = s.tickCount + partial;
        int life = Math.max(s.getLife(), 1);
        float vis = (float) (NexusStrikeFx.smooth(age / 2.0) * NexusStrikeFx.clamp01((life - age) / 3.0));
        if (vis <= 0.01F) {
            return;
        }
        double half = NexusConfig.slashWidth() * 0.5 * (0.8 + 0.04 * age);
        double alpha = Math.toRadians(72.0);
        double rr = half / Math.sin(alpha);
        int n = 34;

        // --- ana yay: uc katman (alt / orta / ust), orta en parlak ve en genis
        double[][] layersDef = {{-0.34, 0.80, 0.62}, {0.34, 0.80, 0.62}, {0.0, 1.0, 1.0}};
        for (double[] l : layersDef) {
            arcPoints(pos, fwd, right, rr * l[1], alpha, n, l[0]);
            NexusStrikeFx.layers(n, 0.26 * l[1], vis * (float) l[2], true);
        }
        // --- onde dikey boyutsal yarik
        for (int i = 0; i < 14; i++) {
            double sv = i / 13.0;
            double prof = Math.pow(Math.sin(Math.PI * sv), 0.7);
            NexusStrikeFx.PX[i] = pos.x + fwd.x * 0.25;
            NexusStrikeFx.PY[i] = pos.y - 1.35 + 2.7 * sv;
            NexusStrikeFx.PZ[i] = pos.z + fwd.z * 0.25;
            NexusStrikeFx.PW0[i] = (float) prof;
            NexusStrikeFx.PA[i] = (float) Math.pow(prof, 0.45);
        }
        NexusStrikeFx.layers(14, 0.085, vis, true);

        // --- arkada hayalet yaylar (sonra gelenler daha soluk ve dar)
        for (int k = 1; k <= 5; k++) {
            Vec3 gp = pos.subtract(vel.scale(0.85 * k));
            arcPoints(gp, fwd, right, rr * (1.0 - 0.06 * k), alpha * (1.0 - 0.03 * k), 26, 0.0);
            NexusStrikeFx.layers(26, 0.17 * (1.0 - 0.12 * k), vis * (float) (0.5 / Math.pow(k, 0.8)), false);
        }
        // --- kanat uclarindan geriye uzayan seritler
        for (int side = -1; side <= 1; side += 2) {
            double fo = rr * Math.cos(alpha) - rr;
            double ro = rr * Math.sin(alpha) * side;
            double tail = 3.2 + 1.2 * Math.sin(age * 0.6 + side);
            for (int i = 0; i < 10; i++) {
                double sv = i / 9.0;
                NexusStrikeFx.PX[i] = pos.x + fwd.x * (fo - tail * sv) + right.x * (ro + side * 0.35 * sv);
                NexusStrikeFx.PY[i] = pos.y + 0.15 * Math.sin(sv * 6.0 + age);
                NexusStrikeFx.PZ[i] = pos.z + fwd.z * (fo - tail * sv) + right.z * (ro + side * 0.35 * sv);
                NexusStrikeFx.PW0[i] = (float) Math.pow(1.0 - sv, 0.8);
                NexusStrikeFx.PA[i] = (float) Math.pow(1.0 - sv, 0.9);
            }
            NexusStrikeFx.layers(10, 0.07, vis * 0.9F, false);
        }
        // --- arkaya akan kristal parcalar ve kivilcimlar (deterministik, rastgelelik yok)
        for (int i = 0; i < 16; i++) {
            double along = (i * 0.371 + age * 0.33) % 1.0;
            double lateral = Math.sin(i * 2.17) * half * 0.9;
            double yy = Math.sin(i * 5.3) * 0.55;
            Vec3 p = pos.subtract(fwd.scale(0.4 + along * 4.2)).add(right.scale(lateral)).add(0.0, yy, 0.0);
            float a = vis * (float) Math.pow(1.0 - along, 1.2);
            if (i % 3 == 0) {
                Vec3 d = fwd.scale(-1.0).add(right.scale(Math.signum(lateral) * 0.25)).normalize();
                NexusStrikeFx.shard(NexusStrikeFx.BODY, p, d.x, d.y, d.z, 0.55 + 0.3 * Math.sin(i), 0.07, 1.0F, 1.0F, 1.0F, a);
            } else {
                NexusStrikeFx.shard(NexusStrikeFx.SPARK, p, -fwd.x, 0.0, -fwd.z, 0.35, 0.035, 0.85F, 0.5F, 1.0F, a);
            }
        }
        // --- firlatma ani: genisleyen halka + parlama
        if (age < 7.0) {
            double q = age / 7.0;
            Vec3 p0 = pos.subtract(vel.scale(age));
            int m = ringPoints(p0, right, fwd, 0.7 + 2.9 * NexusStrikeFx.easeOut(q), 36, 0.03);
            NexusStrikeFx.layers(m, 0.02 + 0.11 * (1.0 - q), (float) Math.pow(1.0 - q, 1.2), true);
            NexusStrikeFx.flash(p0, 3.0 * (0.4 + q), 0.0, 0.95F, 0.8F, 1.0F, (float) Math.pow(1.0 - q, 1.3));
        }
        // --- yolundaki canlilarda kisa capraz kesik parlamasi (yalnizca gorsel; hasar sunucuda)
        if (age > 3.5) {
            AABB box = new AABB(pos, pos).inflate(half * 0.9, 1.2, half * 0.9);
            java.util.Set<Integer> done = GLINTED.computeIfAbsent(s.getId(), k -> new java.util.HashSet<>());
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, le -> le.isAlive() && !le.isSpectator())) {
                if (done.add(e.getId())) {
                    Glint g = new Glint();
                    g.pos = e.getBoundingBox().getCenter();
                    g.start = now;
                    g.tilt = (e.getId() % 7) * 0.35 - 1.0;
                    GLINTS.add(g);
                }
            }
        }
    }

    private static void drawGlint(Glint g, double age) {
        double q = age / 9.0;
        float a = (float) Math.pow(1.0 - q, 1.3);
        Vec3 lv = new Vec3(NexusStrikeFx.lx, NexusStrikeFx.ly, NexusStrikeFx.lz);
        Vec3 uv = new Vec3(NexusStrikeFx.ux, NexusStrikeFx.uy, NexusStrikeFx.uz);
        for (int k = 0; k < 2; k++) {
            double th = g.tilt + (k == 0 ? 0.55 : -0.55);
            Vec3 d = lv.scale(Math.cos(th)).add(uv.scale(Math.sin(th)));
            Vec3 pp = lv.scale(-Math.sin(th)).add(uv.scale(Math.cos(th)));
            int m = NexusStrikeFx.fillLine(g.pos, d, pp, 1.0 * (0.5 + 0.7 * NexusStrikeFx.easeOut(q * 2.2)), -1.0, 1.0, 0.0, 10);
            NexusStrikeFx.layers(m, 0.05 * (1.0 - q) + 0.01, a, false);
        }
        NexusStrikeFx.flash(g.pos, 1.3 * (0.5 + 0.8 * NexusStrikeFx.easeOut(q * 2.0)), 0.0, 0.95F, 0.8F, 1.0F, a);
    }

    // ================================================================== CARPISMA

    private static void drawImpact(Impact im, double age) {
        double radius = NexusConfig.slashImpactRadius();
        double sc = radius / 3.5;
        Vec3 n = new Vec3(im.face.getStepX(), im.face.getStepY(), im.face.getStepZ());
        Vec3 t1;
        Vec3 t2;
        if (im.face.getAxis().isVertical()) {
            t1 = new Vec3(1.0, 0.0, 0.0);
            t2 = new Vec3(0.0, 0.0, 1.0);
        } else {
            t2 = new Vec3(0.0, 1.0, 0.0);
            t1 = n.cross(t2).normalize();
        }
        Vec3 c = im.pos;
        Random rnd = new Random(im.seed);
        float fadeAll = age < 22.0 ? 1.0F : (float) Math.pow(1.0 - (age - 22.0) / (IMPACT_LIFE - 22.0), 1.5);

        // 1) yuzeye yayilan catlak dokusu (uc katman, hizla buyur, uzun kalir)
        double grow = NexusStrikeFx.easeOut(age / 4.5);
        crackQuad(c, t1, t2, n, radius * 1.40 * grow, 0.0, fadeAll);
        crackQuad(c, t1, t2, n, radius * 0.98 * grow, 0.41, fadeAll * 0.85F);
        crackQuad(c, t1, t2, n, radius * 0.62 * grow, 1.10, fadeAll * 0.95F);

        // 2) parlayan catlak aglari: 12 ana catlak, her birinden bir dal
        for (int i = 0; i < 12; i++) {
            double th = (i / 12.0) * Math.PI * 2.0 + (rnd.nextDouble() - 0.5) * 0.35;
            double len = radius * (1.15 + rnd.nextDouble() * 0.85);
            double delay = rnd.nextDouble() * 2.0;
            double gi = NexusStrikeFx.easeOut((age - delay) / (6.0 + rnd.nextDouble() * 3.0));
            long cs = im.seed * 31L + i;
            if (gi > 0.0) {
                crack(c, t1, t2, n, th, len, gi, new Random(cs), fadeAll, 0.075 * sc + 0.02);
                if (gi > 0.45) {   // dal
                    Random br = new Random(cs + 99L);
                    double bt = th + (br.nextBoolean() ? 0.62 : -0.62);
                    crack(c.add(t1.scale(Math.cos(th) * len * 0.42 * gi)).add(t2.scale(Math.sin(th) * len * 0.42 * gi)), t1, t2, n,
                            bt, len * 0.45, (gi - 0.4) / 0.6, br, fadeAll * 0.9F, 0.045 * sc + 0.012);
                }
            }
        }

        // 3) sok halkalari (yuzey duzleminde genisleyen)
        for (int k = 0; k < 3; k++) {
            double q = NexusStrikeFx.clamp01((age - 0.9 * k) / 9.0);
            if (q <= 0.0 || q >= 1.0) {
                continue;
            }
            int m = ringPoints(c.add(n.scale(0.05)), t1, t2, radius * (0.4 + 1.9 * NexusStrikeFx.easeOut(q)) * (1.0 - 0.12 * k), 44, 0.025);
            NexusStrikeFx.layers(m, (0.02 + 0.10 * (1.0 - q)) * sc, (float) Math.pow(1.0 - q, 1.5), true);
        }

        // 4) yuzeyden firlayan koyu kristal parcalar (once buyur, sonra cekilir)
        for (int i = 0; i < 16; i++) {
            double th = rnd.nextDouble() * Math.PI * 2.0;
            double rho = (0.05 + rnd.nextDouble() * 0.8) * radius;
            double ang = Math.toRadians(8.0 + rnd.nextDouble() * 42.0);
            double h = (0.9 + rnd.nextDouble() * 1.5) * sc * 1.1;
            double wd = (0.7 + rnd.nextDouble() * 0.6) * 0.16;
            double d0 = rnd.nextDouble() * 2.5;
            double g = NexusStrikeFx.easeOut((age - d0) / 3.5) * (1.0 - NexusStrikeFx.clamp01((age - 16.0) / 10.0));
            if (g <= 0.0) {
                continue;
            }
            Vec3 radial = t1.scale(Math.cos(th)).add(t2.scale(Math.sin(th)));
            Vec3 base = c.add(radial.scale(rho)).add(n.scale(0.02));
            Vec3 d = n.scale(Math.cos(ang)).add(radial.scale(Math.sin(ang)));
            NexusStrikeFx.shard(NexusStrikeFx.BODY, base, d.x, d.y, d.z, h * g, wd, 1.0F, 1.0F, 1.0F, fadeAll);
        }

        // 5) yukselen isik sutunlari (kisa omurlu)
        double pq = NexusStrikeFx.clamp01((age - 1.0) / 11.0);
        if (pq > 0.0 && pq < 1.0) {
            for (int i = 0; i < 5; i++) {
                double th = rnd.nextDouble() * Math.PI * 2.0;
                double rho = rnd.nextDouble() * radius * 0.45;
                double hh = (3.0 + rnd.nextDouble() * 3.0) * sc * NexusStrikeFx.easeOut(pq * 3.0);
                Vec3 base = c.add(t1.scale(Math.cos(th) * rho)).add(t2.scale(Math.sin(th) * rho));
                for (int j = 0; j < 8; j++) {
                    double sv = j / 7.0;
                    Vec3 p = base.add(n.scale(hh * sv));
                    NexusStrikeFx.PX[j] = p.x;
                    NexusStrikeFx.PY[j] = p.y;
                    NexusStrikeFx.PZ[j] = p.z;
                    double prof = Math.pow(Math.sin(Math.PI * Math.pow(sv, 0.6)), 0.8);
                    NexusStrikeFx.PW0[j] = (float) prof;
                    NexusStrikeFx.PA[j] = (float) Math.pow(prof, 0.5);
                }
                NexusStrikeFx.layers(8, 0.05 * sc + 0.015, (float) Math.pow(1.0 - pq, 1.2), false);
            }
        }

        // 6) savrulan enkaz (balistik; dunya yercekimi)
        for (int i = 0; i < 22; i++) {
            double th = rnd.nextDouble() * Math.PI * 2.0;
            double vh = 0.10 + rnd.nextDouble() * 0.38;
            double vv = 0.14 + rnd.nextDouble() * 0.42;
            double t0 = rnd.nextDouble() * 1.5;
            double t = age - t0;
            if (t < 0.0 || t > 18.0) {
                continue;
            }
            Vec3 radial = t1.scale(Math.cos(th)).add(t2.scale(Math.sin(th)));
            Vec3 v0 = radial.scale(vh).add(n.scale(vv));
            Vec3 p = c.add(v0.scale(t)).add(0.0, -0.5 * 0.022 * t * t, 0.0);
            Vec3 vnow = v0.add(0.0, -0.022 * t, 0.0);
            Vec3 d = vnow.lengthSqr() < 1.0E-9 ? n : vnow.normalize();
            NexusStrikeFx.shard(NexusStrikeFx.SPARK, p, d.x, d.y, d.z, 0.20 + 0.18 * (i % 3), 0.04, 0.8F, 0.45F, 1.0F, (float) (1.0 - t / 18.0));
        }

        // 7) anime tarzi dis cizgileri + buyuk parlama
        double fq = NexusStrikeFx.clamp01(age / 7.0);
        if (fq < 1.0) {
            for (int i = 0; i < 14; i++) {
                double th = (i / 14.0) * Math.PI * 2.0 + rnd.nextDouble() * 0.3;
                double l = radius * (0.7 + rnd.nextDouble() * 0.9) * NexusStrikeFx.easeOut(age / 3.0);
                double l0 = radius * 0.18;
                Vec3 radial = t1.scale(Math.cos(th)).add(t2.scale(Math.sin(th)));
                for (int j = 0; j < 8; j++) {
                    double sv = j / 7.0;
                    Vec3 p = c.add(radial.scale(l0 + (l - l0) * sv)).add(n.scale(0.07 + 0.25 * sv));
                    NexusStrikeFx.PX[j] = p.x;
                    NexusStrikeFx.PY[j] = p.y;
                    NexusStrikeFx.PZ[j] = p.z;
                    NexusStrikeFx.PW0[j] = (float) Math.pow(Math.sin(Math.PI * sv), 0.6);
                    NexusStrikeFx.PA[j] = (float) Math.pow(Math.sin(Math.PI * sv), 0.4);
                }
                NexusStrikeFx.layers(8, 0.06 * (1.0 - fq) * sc + 0.01, (float) Math.pow(1.0 - fq, 1.2), false);
            }
        }
        double q = NexusStrikeFx.clamp01(age / 9.0);
        if (q < 1.0) {
            Vec3 f0 = c.add(n.scale(0.25));
            float inten = (float) Math.pow(1.0 - q, 1.4);
            NexusStrikeFx.flash(f0, 4.4 * sc * (0.45 + 0.9 * NexusStrikeFx.easeOut(q * 1.6)), 0.0, 0.95F, 0.8F, 1.0F, inten);
            NexusStrikeFx.flash(f0, 2.6 * sc * (0.45 + 0.9 * NexusStrikeFx.easeOut(q * 1.6)), Math.PI / 4.0, 1.0F, 1.0F, 1.0F, inten * 0.9F);
        }
    }

    /** Yuzey uzerinde sivrilen, hafif kirik bir catlak (ucu g oraninda uzar; sekil kareden kareye sabit). */
    private static void crack(Vec3 c, Vec3 t1, Vec3 t2, Vec3 n, double th, double len, double g, Random r, float fade, double w) {
        if (g <= 0.0) {
            return;
        }
        Vec3 dir = t1.scale(Math.cos(th)).add(t2.scale(Math.sin(th)));
        Vec3 perp = t1.scale(-Math.sin(th)).add(t2.scale(Math.cos(th)));
        int pts = 9;
        for (int k = 0; k < pts; k++) {
            double s = k / (double) (pts - 1);
            double jit = (r.nextDouble() - 0.5) * 0.26 * len * Math.sin(Math.PI * Math.min(1.0, s * 1.2));
            double dist = len * s * Math.min(1.0, g);
            Vec3 p = c.add(dir.scale(dist)).add(perp.scale(jit * Math.min(1.0, g))).add(n.scale(0.05));
            NexusStrikeFx.PX[k] = p.x;
            NexusStrikeFx.PY[k] = p.y;
            NexusStrikeFx.PZ[k] = p.z;
            NexusStrikeFx.PW0[k] = (float) (Math.pow(1.0 - s, 0.7) * 0.9 + 0.1 * (1.0 - s));
            NexusStrikeFx.PA[k] = (float) Math.min(1.0, 1.3 - s * 0.6);
        }
        NexusStrikeFx.layers(pts, w, fade, true);
    }

    // ================================================================== kamera titremesi

    /** Yakin bir carpismadan gelen kamera titremesi (0..1). ClientEvents kamera acisina ekler. */
    public static float shake(float partial) {
        if (IMPACTS.isEmpty()) {
            return 0.0F;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return 0.0F;
        }
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        double now = mc.level.getGameTime() + partial;
        float best = 0.0F;
        for (Impact im : IMPACTS.values()) {
            double age = now - im.start;
            if (age < 0.0 || age > 10.0) {
                continue;
            }
            double dist = cam.distanceTo(im.pos);
            double amp = Mth.clamp(1.0 - dist / 18.0, 0.0, 1.0) * Math.pow(1.0 - age / 10.0, 1.6);
            best = Math.max(best, (float) amp);
        }
        return best;
    }
}
