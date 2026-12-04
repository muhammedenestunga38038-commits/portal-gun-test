package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Portal gorunumu.
 *
 * Birincil: kendi shader'imiz (assets/portalgun/shaders/core/portal_vortex.*). Tamamen prosedurel girdap:
 * iki derinlik katmani (kameraya gore paralaks), kara delik + parlayan halka, akan enerji damarlari, yildizlar,
 * akan enerji halkasi ve isik halesi. Doku yok, kare atlamasi yok, her cozunurlukte keskin.
 *
 * Yedek: shader yuklenemezse (eski GPU / shader hatasi) katmanli dokulu goruntu otomatik kullanilir.
 *
 * Acilis (iris + parlama), aktif (nabiz) ve kapanis (kuculur + girdap sikisir + parlama) ayni yasam egrisini paylasir.
 */
public class PortalRenderer extends EntityRenderer<PortalEntity> {
    private static final float OPEN_TICKS = 8.0F;
    private static final float QUAD_EXTENT = 1.25F; // shader koordinat uzayinda yari kenar (elips kenari = 1)

    public PortalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(PortalEntity entity) {
        return SWIRL[entity.getColor() == PortalEntity.BLUE ? 0 : 1];
    }

    @Override
    public void render(PortalEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        double time = entity.level().getGameTime() + partialTick;
        float age = entity.tickCount + partialTick;

        // ---- yasam egrisi: acilis (iris) -> aktif -> kapanis
        float open = easeOutBack(Mth.clamp(age / OPEN_TICKS, 0.0F, 1.0F));
        int closeStart = entity.getCloseStart();
        float closeP = closeStart < 0 ? 0.0F
                : Mth.clamp((float) ((time - closeStart) / PortalEntity.CLOSE_TICKS), 0.0F, 1.0F);
        float life = open * (1.0F - smooth(closeP));
        if (life < 0.02F) {
            return;
        }

        int ci = entity.getColor() == PortalEntity.BLUE ? 0 : 1;
        boolean boost = entity.isBoosted();

        Direction nd = entity.getNormal();
        Direction ud = entity.getUp();
        Vec3 n = new Vec3(nd.getStepX(), nd.getStepY(), nd.getStepZ());
        Vec3 u = new Vec3(ud.getStepX(), ud.getStepY(), ud.getStepZ());
        Vec3 r = n.cross(u);

        float pulse = 1.0F + (boost ? 0.04F : 0.022F) * Mth.sin((float) (time * (boost ? 0.5 : 0.26)));
        float openFlash = Mth.clamp(1.0F - age / 7.0F, 0.0F, 1.0F);
        float closeFlash = Mth.sin(closeP * (float) Math.PI);
        float flash = openFlash + closeFlash;

        // ---- kamera paralaksi (kamera yonu, portal duzleminde)
        Vec3 toCam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(entity.getPosition(partialTick));
        double dist = toCam.length();
        double px = dist > 0.01 ? Mth.clamp((float) (toCam.dot(r) / dist), -1.0F, 1.0F) : 0.0;
        double py = dist > 0.01 ? Mth.clamp((float) (toCam.dot(u) / dist), -1.0F, 1.0F) : 0.0;

        if (PortalRenderTypes.available()) {
            renderVortex(entity, poseStack.last(), buffer, life, flash, boost, ci, r, u, px, py, pulse);
        } else {
            renderFallback(entity, poseStack.last(), buffer, time, age, life, closeP, flash, boost, ci, n, r, u, px, py, pulse);
        }
    }

    // ------------------------------------------------------------------ shader (birincil)

    private void renderVortex(PortalEntity entity, PoseStack.Pose pose, MultiBufferSource buffer, float life,
                              float flash, boolean boost, int ci, Vec3 r, Vec3 u, double px, double py, float pulse) {
        VertexConsumer vc = buffer.getBuffer(PortalRenderTypes.vortex());
        float scale = life * pulse;
        double hw = 0.5 * QUAD_EXTENT * scale;
        double hh = 1.0 * QUAD_EXTENT * scale;
        Vec3 c = new Vec3(0.0, 0.05, 0.0); // varlik konumu portal merkezinin 0.05 altinda

        int id = ci + (boost ? 2 : 0);
        float cr = id / 3.0F;
        float cg = Mth.clamp(life, 0.0F, 1.0F);
        float cb = Mth.clamp(flash / 1.5F, 0.0F, 1.0F);
        float seed = ((entity.getId() * 37) % 100) / 100.0F;
        int sx = (int) (px * 1000.0);
        int sy = (int) (py * 1000.0);

        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] k : corners) {
            Vec3 p = c.add(r.scale(hw * k[0])).add(u.scale(hh * k[1]));
            vc.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z)
                    .color(cr, cg, cb, seed)
                    .uv(k[0] * QUAD_EXTENT, k[1] * QUAD_EXTENT)
                    .uv2(sx, sy)
                    .endVertex();
        }
    }

    // ------------------------------------------------------------------ dokulu yedek

    private static final int SEG = 20;
    private static final double[] COS = new double[SEG + 1];
    private static final double[] SIN = new double[SEG + 1];

    static {
        for (int i = 0; i <= SEG; i++) {
            double a = Math.PI * 2.0 * i / SEG;
            COS[i] = Math.cos(a);
            SIN[i] = Math.sin(a);
        }
    }

    private static final ResourceLocation[] SWIRL = {tex("violet", "swirl"), tex("pink", "swirl")};
    private static final ResourceLocation[] RIM = {tex("violet", "rim"), tex("pink", "rim")};
    private static final ResourceLocation[] GLOW = {tex("violet", "glow"), tex("pink", "glow")};

    private static ResourceLocation tex(String color, String part) {
        return new ResourceLocation(PortalGunMod.MODID, "textures/entity/portal_" + color + "_" + part + ".png");
    }

    private void renderFallback(PortalEntity entity, PoseStack.Pose pose, MultiBufferSource buffer, double time,
                                float age, float life, float closeP, float flash, boolean boost, int ci,
                                Vec3 n, Vec3 r, Vec3 u, double px, double py, float pulse) {
        double dirSign = ci == 0 ? 1.0 : -1.0;
        double spin = boost ? 1.8 : 1.0;
        double baseRot = time * 0.045 * spin * dirSign + closeP * closeP * 2.6 * dirSign;
        float flick = 0.93F + 0.07F * Mth.sin((float) (time * 0.83 + entity.getId()));
        float bright = 1.0F + 0.55F * flash;
        int full = LightTexture.FULL_BRIGHT;

        Vec3 c0 = new Vec3(0.0, 0.05, 0.0);
        float hw = 0.5F * life * pulse;
        float hh = 1.0F * life * pulse;

        float haloA = Mth.clamp(0.50F * life * bright, 0.0F, 0.95F);
        disc(buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW[ci])), pose, c0, r, u, hw * 1.9F, hh * 1.9F,
                0.0, 1.0F, 1F, 1F, 1F, haloA, 1.0F, n, full);

        VertexConsumer swirl = buffer.getBuffer(RenderType.entityTranslucentEmissive(SWIRL[ci]));
        disc(swirl, pose, c0, r, u, hw * 0.97F, hh * 0.97F, baseRot, 1.0F, 1F, 1F, 1F,
                0.92F * flick * life, 1.0F, n, full);
        Vec3 c1 = c0.add(r.scale(px * 0.07 * life)).add(u.scale(py * 0.14 * life));
        disc(swirl, pose, c1, r, u, hw * 0.78F, hh * 0.78F, -baseRot * 1.7 + 1.1, 0.78F, 1.1F, 1.1F, 1.1F,
                0.75F * flick * life, 0.0F, n, full);
        Vec3 c2 = c0.add(r.scale(px * 0.14 * life)).add(u.scale(py * 0.28 * life));
        disc(swirl, pose, c2, r, u, hw * 0.46F, hh * 0.46F, baseRot * 2.6 + 2.3, 0.55F, 1.2F, 1.2F, 1.2F,
                Mth.clamp(0.9F * flick * life * bright, 0.0F, 1.0F), 0.0F, n, full);

        VertexConsumer rim = buffer.getBuffer(RenderType.entityTranslucentEmissive(RIM[ci]));
        float rimA = Mth.clamp(0.95F * life * bright, 0.0F, 1.0F);
        disc(rim, pose, c0, r, u, hw * 1.25F, hh * 1.25F, time * 0.012 * dirSign * spin, 1.0F, 1F, 1F, 1F,
                rimA, 1.0F, n, full);
        disc(rim, pose, c0, r, u, hw * 1.27F, hh * 1.27F, -time * 0.017 * dirSign * spin + 0.9, 1.0F, 1F, 1F, 1F,
                rimA * 0.55F, 1.0F, n, full);
    }

    /** Doku dairesini elips seklindeki bir yelpazeye kaplar (iki halka: ic tam opak, dis kenara dogru solar). */
    private static void disc(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, Vec3 r, Vec3 u, double hw, double hh,
                             double rot, float uvScale, float cr, float cg, float cb, float alpha,
                             float edgeFloor, Vec3 n, int light) {
        final double inner = 0.65;
        double cosR = Math.cos(rot);
        double sinR = Math.sin(rot);
        float ea = alpha * edgeFloor;
        for (int i = 0; i < SEG; i++) {
            double c0 = COS[i];
            double s0 = SIN[i];
            double c1 = COS[i + 1];
            double s1 = SIN[i + 1];
            double x0 = c0 * cosR - s0 * sinR;
            double y0 = s0 * cosR + c0 * sinR;
            double x1 = c1 * cosR - s1 * sinR;
            double y1 = s1 * cosR + c1 * sinR;

            Vec3 e0 = r.scale(hw * c0).add(u.scale(hh * s0));
            Vec3 e1 = r.scale(hw * c1).add(u.scale(hh * s1));
            Vec3 m0 = c.add(e0.scale(inner));
            Vec3 m1 = c.add(e1.scale(inner));
            Vec3 p0 = c.add(e0);
            Vec3 p1 = c.add(e1);

            float um0 = (float) (0.5 + 0.5 * uvScale * inner * x0);
            float vm0 = (float) (0.5 + 0.5 * uvScale * inner * y0);
            float um1 = (float) (0.5 + 0.5 * uvScale * inner * x1);
            float vm1 = (float) (0.5 + 0.5 * uvScale * inner * y1);
            float up0 = (float) (0.5 + 0.5 * uvScale * x0);
            float vp0 = (float) (0.5 + 0.5 * uvScale * y0);
            float up1 = (float) (0.5 + 0.5 * uvScale * x1);
            float vp1 = (float) (0.5 + 0.5 * uvScale * y1);

            vert(vc, pose, c, 0.5F, 0.5F, cr, cg, cb, alpha, n, light);
            vert(vc, pose, m0, um0, vm0, cr, cg, cb, alpha, n, light);
            vert(vc, pose, m1, um1, vm1, cr, cg, cb, alpha, n, light);
            vert(vc, pose, m1, um1, vm1, cr, cg, cb, alpha, n, light);
            vert(vc, pose, m0, um0, vm0, cr, cg, cb, alpha, n, light);
            vert(vc, pose, p0, up0, vp0, cr, cg, cb, ea, n, light);
            vert(vc, pose, p1, up1, vp1, cr, cg, cb, ea, n, light);
            vert(vc, pose, m1, um1, vm1, cr, cg, cb, alpha, n, light);
        }
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float tu, float tv,
                             float r, float g, float b, float a, Vec3 n, int light) {
        vc.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z)
                .color(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F),
                        Mth.clamp(a, 0.0F, 1.0F))
                .uv(tu, tv)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(pose.normal(), (float) n.x, (float) n.y, (float) n.z)
                .endVertex();
    }

    private static float smooth(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    /** Acilista hafif tasip oturan "iris" egrisi. */
    private static float easeOutBack(float t) {
        float c1 = 1.35F;
        float c3 = c1 + 1.0F;
        float x = t - 1.0F;
        return 1.0F + c3 * x * x * x + c1 * x * x;
    }
}
