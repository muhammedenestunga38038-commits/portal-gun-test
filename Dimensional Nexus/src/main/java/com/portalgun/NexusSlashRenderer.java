package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Nexus Slash cizimi.
 * Ucus: genis kavisli enerji kesigi (kendi shader'imiz; yoksa dokulu yedek) + capraz ikinci "boyutsal kesik" yuzeyi.
 * Carpisma: yuzeye yayilan gerceklik catlaklari + genisleyen enerji halkasi, akici belirme ve kaybolma.
 */
public class NexusSlashRenderer extends EntityRenderer<NexusSlashEntity> {
    private static final ResourceLocation WAVE_TEX = new ResourceLocation(PortalGunMod.MODID, "textures/entity/nexus_wave.png");
    private static final ResourceLocation CRACK_TEX = new ResourceLocation(PortalGunMod.MODID, "textures/entity/nexus_crack.png");
    private static final ResourceLocation RING_TEX = new ResourceLocation(PortalGunMod.MODID, "textures/entity/portal_violet_rim.png");

    public NexusSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(NexusSlashEntity entity) {
        return WAVE_TEX;
    }

    @Override
    public boolean shouldRender(NexusSlashEntity entity, Frustum frustum, double x, double y, double z) {
        return true; // genis ve hizli: kirpma yok
    }

    @Override
    public void render(NexusSlashEntity entity, float yaw, float partial, PoseStack ps, MultiBufferSource buffer, int light) {
        if (entity.getPhase() == 0) {
            renderFlight(entity, partial, ps, buffer);
        } else {
            renderImpact(entity, partial, ps, buffer);
        }
    }

    // ------------------------------------------------------------------ ucus

    private void renderFlight(NexusSlashEntity entity, float partial, PoseStack ps, MultiBufferSource buffer) {
        Vec3 vel = entity.getDeltaMovement();
        Vec3 fwd = new Vec3(vel.x, 0.0, vel.z);
        if (fwd.lengthSqr() < 1.0E-4) {
            return;
        }
        fwd = fwd.normalize();
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = fwd.cross(up);

        float age = entity.tickCount + partial;
        int life = Math.max(entity.getLife(), 1);
        float fadeIn = Mth.clamp(age / 2.0F, 0.0F, 1.0F);
        float fadeOut = Mth.clamp((life - age) / 3.0F, 0.0F, 1.0F);
        float visible = smooth(fadeIn) * fadeOut;
        if (visible <= 0.01F) {
            return;
        }
        double hw = NexusConfig.slashWidth() * 0.5 * (0.8 + 0.04 * age);
        double hd = hw * 0.55;
        PoseStack.Pose pose = ps.last();

        if (PortalRenderTypes.slashAvailable()) {
            VertexConsumer vc = buffer.getBuffer(PortalRenderTypes.slash());
            float seed = ((entity.getId() * 53) % 100) / 100.0F;
            // yatay ana yay + hafif yukselen ikinci yay (derinlik)
            shaderQuad(vc, pose, right, fwd, hw, hd, 0.0F, visible, 0.9F, seed);
            shaderQuad(vc, pose, right, fwd, hw * 0.82, hd * 0.82, 0.18F, visible * 0.8F, 0.6F, seed + 0.31F);
            // capraz dikey "boyutsal kesik" yuzeyi
            shaderQuad(vc, pose, up, fwd, hw * 0.62, hd * 0.8, 0.0F, visible * 0.7F, 0.7F, seed + 0.62F);
        } else {
            VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WAVE_TEX));
            textureQuad(vc, pose, right, fwd, hw, hd, 0.0F, visible);
            textureQuad(vc, pose, right, fwd, hw * 0.85, hd * 0.85, 0.15F, visible * 0.6F);
        }
    }

    /** u: yanlara (eksen), v: 0 = on, 1 = arka. */
    private static void shaderQuad(VertexConsumer vc, PoseStack.Pose pose, Vec3 axis, Vec3 fwd, double hw, double hd,
                                   float yOff, float visible, float power, float seed) {
        float r = 1.0F;       // tur: Nexus Slash
        float b = Mth.clamp(power / 1.5F, 0.0F, 1.0F);
        corner(vc, pose, axis, fwd, -hw, hd, yOff, 0.0F, 0.0F, r, visible, b, seed);
        corner(vc, pose, axis, fwd, hw, hd, yOff, 1.0F, 0.0F, r, visible, b, seed);
        corner(vc, pose, axis, fwd, hw, -hd, yOff, 1.0F, 1.0F, r, visible, b, seed);
        corner(vc, pose, axis, fwd, -hw, -hd, yOff, 0.0F, 1.0F, r, visible, b, seed);
    }

    private static void corner(VertexConsumer vc, PoseStack.Pose pose, Vec3 axis, Vec3 fwd, double a, double f, float yOff,
                               float u, float v, float cr, float cg, float cb, float ca) {
        Vec3 p = axis.scale(a).add(fwd.scale(f));
        vc.vertex(pose.pose(), (float) p.x, (float) p.y + yOff, (float) p.z)
                .color(cr, cg, cb, Mth.clamp(ca, 0.0F, 1.0F))
                .uv(u, v)
                .endVertex();
    }

    private static void textureQuad(VertexConsumer vc, PoseStack.Pose pose, Vec3 right, Vec3 fwd, double hw, double hd,
                                    float y, float alpha) {
        tex(vc, pose, right.scale(-hw).add(fwd.scale(hd)), y, 0.0F, 0.0F, alpha);
        tex(vc, pose, right.scale(hw).add(fwd.scale(hd)), y, 1.0F, 0.0F, alpha);
        tex(vc, pose, right.scale(hw).add(fwd.scale(-hd)), y, 1.0F, 1.0F, alpha);
        tex(vc, pose, right.scale(-hw).add(fwd.scale(-hd)), y, 0.0F, 1.0F, alpha);
    }

    // ------------------------------------------------------------------ carpisma

    private void renderImpact(NexusSlashEntity entity, float partial, PoseStack ps, MultiBufferSource buffer) {
        if (entity.level() == null) {
            return;
        }
        float it = (float) (entity.level().getGameTime() - entity.getPhaseStart()) + partial;
        if (it < 0.0F || it > NexusSlashEntity.IMPACT_TICKS) {
            return;
        }
        Direction face = entity.getFace();
        Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 t1;
        Vec3 t2;
        if (face.getAxis().isVertical()) {
            t1 = new Vec3(1.0, 0.0, 0.0);
            t2 = new Vec3(0.0, 0.0, 1.0);
        } else {
            t2 = new Vec3(0.0, 1.0, 0.0);
            t1 = n.cross(t2).normalize();
        }
        double radius = NexusConfig.slashImpactRadius();
        PoseStack.Pose pose = ps.last();

        // gerceklik catlaklari: hizla yayilir, bir sure kalir, sonra solar
        float grow = easeOut(Mth.clamp(it / 3.5F, 0.0F, 1.0F));
        float crackAlpha = it < 6.0F ? 1.0F : Mth.clamp(1.0F - (it - 6.0F) / (NexusSlashEntity.IMPACT_TICKS - 6.0F), 0.0F, 1.0F);
        VertexConsumer cracks = buffer.getBuffer(RenderType.entityTranslucentEmissive(CRACK_TEX));
        double c1 = radius * 1.25 * grow;
        planeQuad(cracks, pose, n, t1, t2, c1, 0.0, 0.04, crackAlpha, 0.0);
        planeQuad(cracks, pose, n, t1, t2, c1 * 0.7, 0.0, 0.05, crackAlpha * 0.8F, 0.41);
        planeQuad(cracks, pose, n, t1, t2, c1 * 0.45, 0.0, 0.06, crackAlpha * 0.9F, 1.1);

        // enerji halkasi: genisleyen, solan
        float ringK = Mth.clamp(it / 9.0F, 0.0F, 1.0F);
        float ringAlpha = (1.0F - ringK) * (1.0F - ringK);
        VertexConsumer ring = buffer.getBuffer(RenderType.entityTranslucentEmissive(RING_TEX));
        double rr = radius * 1.7 * easeOut(ringK);
        planeQuad(ring, pose, n, t1, t2, rr, 0.0, 0.07, ringAlpha, it * 0.05);
    }

    /** Yuzeye (normal n) yatirilmis, merkez etrafinda rot kadar dondurulmus kare. */
    private static void planeQuad(VertexConsumer vc, PoseStack.Pose pose, Vec3 n, Vec3 t1, Vec3 t2, double half,
                                  double offsetAlong, double lift, float alpha, double rot) {
        if (half < 0.01 || alpha <= 0.01F) {
            return;
        }
        double c = Math.cos(rot);
        double s = Math.sin(rot);
        Vec3 a1 = t1.scale(c).add(t2.scale(s));
        Vec3 a2 = t2.scale(c).subtract(t1.scale(s));
        Vec3 base = n.scale(lift + offsetAlong);
        tex(vc, pose, base.add(a1.scale(-half)).add(a2.scale(-half)), 0.0F, 0.0F, 0.0F, alpha);
        tex(vc, pose, base.add(a1.scale(half)).add(a2.scale(-half)), 0.0F, 1.0F, 0.0F, alpha);
        tex(vc, pose, base.add(a1.scale(half)).add(a2.scale(half)), 0.0F, 1.0F, 1.0F, alpha);
        tex(vc, pose, base.add(a1.scale(-half)).add(a2.scale(half)), 0.0F, 0.0F, 1.0F, alpha);
    }

    private static void tex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float yOff, float u, float v, float a) {
        vc.vertex(pose.pose(), (float) p.x, (float) p.y + yOff, (float) p.z)
                .color(1.0F, 1.0F, 1.0F, Mth.clamp(a, 0.0F, 1.0F))
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    private static float smooth(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    private static float easeOut(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return 1.0F - (1.0F - c) * (1.0F - c);
    }
}
