package com.portalgun;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Boyutsal Kalkan gorunumu (istemci). Kalkanin durumu oyunun senkronladigi "esya kullanma" durumundan turetilir
 * (NexusShield.isRaised), bu yuzden her oyuncu icin, birinci ve ucuncu sahista ayni sekilde ve ek paket olmadan calisir.
 *
 * Gorunum: oyuncunun onunde, kilicin ucundan acilan, kismen kuresel bir enerji ag levhasi. Eliptik levha, altigen
 * hucreli yarisaydam bir dolgu + parlayan hucre cizgileri (iki katman, ters yonde kayar: derinlik), parlayan iki
 * katli kenar halkasi, doner rune yaylari, kenardan cikan koyu kristal parcalar ve yanip sonen yildizlardan olusur.
 *
 *  - Olusma: levha merkezden disa dogru acilir (parlak bir on kenar ile), hafif tasar ve yerine oturur.
 *  - Acik: yavas nabiz, akan hucre cizgileri.
 *  - Darbe: kalkan hasar emdiginde merkezden/yuzeyden genisleyen bir dalga ve parlama.
 *  - Kapanma: merkeze dogru cokup kaybolur, son anda kisa bir parlama.
 * Ayni gecis NexusStrikeFx'in ortak katmanlarina yazar; yaklasik 700-900 kose / oyuncu.
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class NexusShieldFx {
    private static final int NR = 8;      // halka sayisi (merkezden kenara)
    private static final int NS = 40;     // bolme sayisi (cevre)
    private static final double PHI_M = Math.toRadians(62.0);   // levhanin yatay yari acisi
    private static final double PSI_H = Math.toRadians(40.0);   // dikey yari acisi
    private static final double PSI_C = Math.toRadians(5.0);    // levha merkezi hafif yukarida
    private static final double R_FULL = 1.7;                   // tam acik yaricap (blok)

    /** Bir oyuncunun kalkan durumu (istemcide, her tikte guncellenir). */
    private static final class State {
        double start;
        double end = -1.0;
        float kEnd;
        int lastHurt;
        final List<double[]> ripples = new ArrayList<>();   // {baslangic tiki, u, v}
    }

    private static final Map<Integer, State> STATES = new HashMap<>();

    private NexusShieldFx() {
    }

    // ================================================================== durum izleme

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            STATES.clear();
            return;
        }
        long now = level.getGameTime();
        for (AbstractClientPlayer p : level.players()) {
            State st = STATES.get(p.getId());
            if (NexusShield.isRaised(p)) {
                if (st == null) {
                    st = new State();
                    st.start = now;
                    st.lastHurt = p.hurtTime;
                    STATES.put(p.getId(), st);
                } else if (st.end >= 0.0) {
                    st.start = now - raiseOf(st, now) * NexusShield.FORM_TICKS;   // kapanirken tekrar kalkti: kaldigi yerden devam
                    st.end = -1.0;
                }
                if (p.hurtTime > st.lastHurt) {                                    // kalkan acikken darbe alindi: dalga
                    Random r = new Random(p.getId() * 31L + now);
                    st.ripples.add(new double[] {now, (r.nextDouble() - 0.5) * 1.0, (r.nextDouble() - 0.35) * 0.9});
                }
                st.lastHurt = p.hurtTime;
            } else if (st != null) {
                if (st.end < 0.0) {
                    st.kEnd = raiseOf(st, now);
                    st.end = now;
                } else if (now - st.end > NexusShield.CLOSE_TICKS + 2) {
                    STATES.remove(p.getId());
                }
            }
            if (st != null) {
                final double t = now;
                st.ripples.removeIf(rp -> t - rp[0] > 12.0);
            }
        }
        STATES.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    /** 0..1: kalkanin dogrusal acilma durumu (olusurken artar, kapanirken azalir). */
    private static float raiseOf(State st, double now) {
        if (st.end < 0.0) {
            return (float) Mth.clamp((now - st.start) / NexusShield.FORM_TICKS, 0.0, 1.0);
        }
        double c = Mth.clamp((now - st.end) / NexusShield.CLOSE_TICKS, 0.0, 1.0);
        return (float) (st.kEnd * (1.0 - c));
    }

    /** Bir varligin kalkan acilma durumu (0 = kapali). 3. sahis pozu ve kilic cizimi kullanir. */
    public static float raise(LivingEntity entity, float partial) {
        State st = STATES.get(entity.getId());
        return st == null ? 0.0F : raiseOf(st, entity.level().getGameTime() + partial);
    }

    /** Yerel oyuncunun kalkan durumu: kilicin kristali ve halkalari parlasin diye. */
    public static float localRaise(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0.0F : raise(mc.player, partial);
    }

    // ================================================================== cizim

    static void draw(ClientLevel level, double now, float partial) {
        if (STATES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        for (AbstractClientPlayer p : level.players()) {
            State st = STATES.get(p.getId());
            if (st == null) {
                continue;
            }
            float k = raiseOf(st, now);
            if (k <= 0.002F) {
                continue;
            }
            double dx = p.getX() - NexusStrikeFx.cx;
            double dz = p.getZ() - NexusStrikeFx.cz;
            if (dx * dx + dz * dz > 80.0 * 80.0) {
                continue;
            }
            boolean ownView = p == mc.player && mc.options.getCameraType().isFirstPerson();
            drawShield(p, st, k, now, partial, ownView ? 0.7F : 1.0F);
        }
    }

    private static double easeOutBack(double x) {
        double c1 = 1.70158;
        double c3 = c1 + 1.0;
        double t = x - 1.0;
        return 1.0 + c3 * t * t * t + c1 * t * t;
    }

    // yuzey noktalari icin ortak gecici diziler (yalnizca cizim is parcacigi)
    private static final double[] MX = new double[(NR + 1) * (NS + 1)];
    private static final double[] MY = new double[(NR + 1) * (NS + 1)];
    private static final double[] MZ = new double[(NR + 1) * (NS + 1)];
    private static final float[] MA = new float[(NR + 1) * (NS + 1)];
    private static final float[] ME = new float[(NR + 1) * (NS + 1)];

    private static Vec3 shellDir(Vec3 f, Vec3 right, Vec3 up, double u, double v) {
        double phi = u * PHI_M;
        double psi = PSI_C + v * PSI_H;
        double cp = Math.cos(psi);
        return f.scale(cp * Math.cos(phi)).add(right.scale(cp * Math.sin(phi))).add(up.scale(Math.sin(psi)));
    }

    private static void drawShield(AbstractClientPlayer p, State st, float k, double now, float partial, float viewMul) {
        double px = Mth.lerp(partial, p.xo, p.getX());
        double py = Mth.lerp(partial, p.yo, p.getY());
        double pz = Mth.lerp(partial, p.zo, p.getZ());
        double yr = Math.toRadians(p.getViewYRot(partial));
        double pr = Math.toRadians(p.getViewXRot(partial) * 0.45);
        Vec3 f = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
        Vec3 right = f.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = right.cross(f).normalize();
        Vec3 o = new Vec3(px, py + p.getEyeHeight() * 0.72, pz).add(f.scale(0.35));

        double ke = NexusStrikeFx.smooth(k);
        double size = 0.45 + 0.55 * easeOutBack(k);                 // tasarak oturur
        double radius = R_FULL * size;
        float alphaG = (float) NexusStrikeFx.smooth(Math.min(1.0, k * 1.7)) * viewMul;
        boolean closing = st.end >= 0.0;
        double front = ke * 1.25;                                    // acilma on kenari (levha yaricapi biriminde)
        double pulse = 0.5 + 0.5 * Math.sin(now * 0.22);

        // ---- levha: iki katman (ters yonde akan paralaks)
        emitShell(o, f, right, up, radius, 1.0, 0.012, 1.0F, true, front, alphaG, now, st, (float) (1.0 - ke));
        emitShell(o, f, right, up, radius * 0.94, 1.4, -0.017, 0.38F, false, front, alphaG, now, st, 0.0F);

        // ---- kenar halkasi: parlayan, nefes alan iki katli serit
        int n = NS + 1;
        for (int j = 0; j < n; j++) {
            double th = Math.PI * 2.0 * j / NS;
            Vec3 d = shellDir(f, right, up, Math.cos(th), Math.sin(th));
            setPoint(j, o, d, radius * 1.002);
            NexusStrikeFx.PW0[j] = (float) (0.78 + 0.22 * Math.sin(th * 5.0 + now * 0.35));
            NexusStrikeFx.PA[j] = 1.0F;
        }
        float rimA = alphaG * (float) (0.8 + 0.2 * pulse) * (float) Math.min(1.0, front * 1.6);
        NexusStrikeFx.layers(n, 0.048 * size, rimA, true);
        for (int j = 0; j < n; j++) {
            double th = Math.PI * 2.0 * j / NS;
            Vec3 d = shellDir(f, right, up, Math.cos(th) * 1.045, Math.sin(th) * 1.045);
            setPoint(j, o, d, radius * 1.0);
            NexusStrikeFx.PW0[j] = 0.7F;
        }
        NexusStrikeFx.layers(n, 0.016 * size, rimA * 0.55F, false);

        // ---- doner rune yaylari (ic halka)
        for (int a = 0; a < 3; a++) {
            double base = now * 0.045 * (a % 2 == 0 ? 1.0 : -1.0) + a * Math.PI * 2.0 / 3.0;
            int m = 14;
            for (int j = 0; j < m; j++) {
                double s = j / (double) (m - 1);
                double th = base + (s - 0.5) * 1.05;
                double rho = 0.66 + 0.06 * Math.sin(now * 0.12 + a);
                Vec3 d = shellDir(f, right, up, rho * Math.cos(th), rho * Math.sin(th));
                setPoint(j, o, d, radius * 1.0);
                double prof = Math.pow(Math.sin(Math.PI * s), 0.8);
                NexusStrikeFx.PW0[j] = (float) prof;
                NexusStrikeFx.PA[j] = (float) Math.pow(prof, 0.5);
            }
            NexusStrikeFx.layers(m, 0.02 * size, alphaG * (float) Math.min(1.0, front * 1.3) * 0.85F, false);
        }

        // ---- kenardan disa uzanan koyu kristal parcalar
        double grow = NexusStrikeFx.easeOut((k - 0.35) / 0.5);
        Random rnd = new Random(p.getId() * 977L);
        for (int i = 0; i < 14; i++) {
            double th = Math.PI * 2.0 * i / 14.0 + (rnd.nextDouble() - 0.5) * 0.25;
            double lenR = 0.20 + rnd.nextDouble() * 0.24;
            double wR = 0.75 + rnd.nextDouble() * 0.5;
            if (grow <= 0.0) {
                continue;
            }
            Vec3 d0 = shellDir(f, right, up, Math.cos(th), Math.sin(th));
            Vec3 d1 = shellDir(f, right, up, Math.cos(th) * 1.10, Math.sin(th) * 1.10);
            Vec3 base = o.add(d0.scale(radius));
            Vec3 dir = d1.subtract(d0).normalize().scale(0.8).add(d0.scale(0.2)).normalize();
            NexusStrikeFx.shard(NexusStrikeFx.BODY, base, dir.x, dir.y, dir.z, lenR * size * grow * (1.0 + 0.15 * pulse),
                    0.055 * size * wR, 1.0F, 1.0F, 1.0F, alphaG * (float) grow);
        }

        // ---- yanip sonen yildizlar (levha uzerinde sabit konumlar)
        Random sr = new Random(p.getId() * 7919L + 5L);
        for (int i = 0; i < 9; i++) {
            double rho = 0.15 + 0.8 * sr.nextDouble();
            double th = sr.nextDouble() * Math.PI * 2.0;
            double phase = sr.nextDouble() * 6.28;
            double sz = 0.12 + sr.nextDouble() * 0.16;
            if (rho > front) {
                continue;
            }
            Vec3 d = shellDir(f, right, up, rho * Math.cos(th), rho * Math.sin(th));
            double tw = 0.5 + 0.5 * Math.sin(now * 0.3 + phase);
            NexusStrikeFx.flash(o.add(d.scale(radius * 0.99)), sz * size * (0.7 + 0.5 * tw), now * 0.02 + phase, 0.9F, 0.75F, 1.0F,
                    alphaG * (float) (0.35 + 0.65 * tw));
        }

        // ---- darbe dalgasinin yuzey parlamasi
        for (double[] rp : st.ripples) {
            double t = (now - rp[0]) / 12.0;
            if (t < 0.0 || t > 1.0) {
                continue;
            }
            Vec3 d = shellDir(f, right, up, rp[1], rp[2]);
            NexusStrikeFx.flash(o.add(d.scale(radius * 0.98)), 0.9 * size * (0.55 + 0.6 * t), 0.0, 0.95F, 0.8F, 1.0F,
                    (float) Math.pow(1.0 - t, 1.3) * alphaG);
        }

        // ---- olusma parlamasi (levha acilirken merkezde) ve kapanis cokus parlamasi
        Vec3 center = o.add(shellDir(f, right, up, 0.0, 0.0).scale(radius * 0.97));
        if (!closing && k < 0.999F) {
            NexusStrikeFx.flash(center, 1.6 * size * (1.0 - 0.5 * ke), 0.0, 0.9F, 0.7F, 1.0F, (float) Math.pow(1.0 - ke, 1.2) * viewMul);
        }
        if (closing) {
            double c = Mth.clamp((now - st.end) / NexusShield.CLOSE_TICKS, 0.0, 1.0);
            NexusStrikeFx.flash(center, 1.2 * size * (0.4 + 0.7 * c), 0.0, 0.95F, 0.8F, 1.0F, (float) Math.sin(Math.PI * c) * 0.9F * viewMul);
        }
    }

    /** ribbon dizilerine, kureye ait bir noktayi (kamera disi, dunya) yazar. */
    private static void setPoint(int i, Vec3 o, Vec3 d, double radius) {
        NexusStrikeFx.PX[i] = o.x + d.x * radius;
        NexusStrikeFx.PY[i] = o.y + d.y * radius;
        NexusStrikeFx.PZ[i] = o.z + d.z * radius;
    }

    /**
     * Eliptik levha yuzeyini cizer. rho 0 (merkez) .. 1 (kenar). reveal: on kenar (front) ile acilir; ripple'lar ve
     * on kenarin parlamasi koseler arasi alfa/parlaklik olarak eklenir. fill=true ise yarisaydam hucre dolgusu da cizilir.
     */
    private static void emitShell(Vec3 o, Vec3 f, Vec3 right, Vec3 up, double radius, double uvMul, double scroll,
                                  float layerAlpha, boolean fill, double front, float alphaG, double now, State st, float leadMul) {
        double uScale = PHI_M * R_FULL / 0.66 * uvMul;     // altigen hucreler dunyada ~0.22 blok
        double vScale = PSI_H * R_FULL / 0.76 * uvMul;
        double cx = NexusStrikeFx.cx;
        double cy = NexusStrikeFx.cy;
        double cz = NexusStrikeFx.cz;
        int w = NS + 1;
        for (int i = 0; i <= NR; i++) {
            double rho = i / (double) NR;
            for (int j = 0; j <= NS; j++) {
                double th = Math.PI * 2.0 * j / NS;
                double u = rho * Math.cos(th);
                double v = rho * Math.sin(th);
                Vec3 d = shellDir(f, right, up, u, v);
                int idx = i * w + j;
                MX[idx] = o.x + d.x * radius - cx;
                MY[idx] = o.y + d.y * radius - cy;
                MZ[idx] = o.z + d.z * radius - cz;
                double reveal = Mth.clamp((front - rho) / 0.22, 0.0, 1.0);
                reveal = reveal * reveal * (3.0 - 2.0 * reveal);
                double lead = Math.exp(-Math.pow((rho - (front - 0.05)) / 0.06, 2.0)) * leadMul * 1.4;
                double rip = 0.0;
                for (double[] rp : st.ripples) {
                    double t = (now - rp[0]) / 12.0;
                    if (t < 0.0 || t > 1.0) {
                        continue;
                    }
                    double dist = Math.hypot(u - rp[1], v - rp[2]);
                    rip += Math.exp(-Math.pow((dist - t * 1.5) / 0.17, 2.0)) * (1.0 - t) * 1.3
                            + Math.exp(-Math.pow(dist / 0.35, 2.0)) * Math.pow(1.0 - t, 2.0) * 0.8;
                }
                double base = 0.30 + 0.70 * Math.pow(rho, 1.4);                 // kenarlara dogru daha belirgin
                double breathe = 0.9 + 0.1 * Math.sin(now * 0.22 + rho * 3.0);
                MA[idx] = (float) Math.min(1.0, (base * breathe * reveal + lead * (reveal > 0.0 ? 1.0 : 0.6) + rip) * layerAlpha) * alphaG;
                ME[idx] = (float) Math.min(1.0, Math.pow(rho, 2.0) * 0.8 + lead * 0.5 + rip * 0.6);
            }
        }
        for (int i = 0; i < NR; i++) {
            for (int j = 0; j < NS; j++) {
                int[] ids = {i * w + j, (i + 1) * w + j, (i + 1) * w + j + 1, i * w + j + 1};
                int[] ii = {i, i + 1, i + 1, i};
                int[] jj = {j, j, j + 1, j + 1};
                for (int q = 0; q < 4; q++) {
                    int id = ids[q];
                    double th = Math.PI * 2.0 * jj[q] / NS;
                    double rho = ii[q] / (double) NR;
                    float tu = (float) (rho * Math.cos(th) * uScale + 0.7);
                    float tv = (float) (rho * Math.sin(th) * vScale + now * scroll);
                    float e = ME[id];
                    if (fill) {
                        NexusStrikeFx.HEXD.add(MX[id], MY[id], MZ[id], tu, tv, 0.13F, 0.03F, 0.30F, MA[id] * 0.7F);
                    }
                    NexusStrikeFx.HEXL.add(MX[id], MY[id], MZ[id], tu, tv, 0.50F + 0.40F * e, 0.20F + 0.50F * e, 1.0F, MA[id]);
                }
            }
        }
    }
}
