package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Nexus Dalgasi: ileri dogru kavisli, genisleyen, parlayan mor hilal (3 hafif kaydirilmis katman). */
public class NexusWaveRenderer extends EntityRenderer<NexusWaveEntity> {
    private static final ResourceLocation TEX = new ResourceLocation(PortalGunMod.MODID, "textures/entity/nexus_wave.png");

    public NexusWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(NexusWaveEntity entity) {
        return TEX;
    }

    @Override
    public void render(NexusWaveEntity entity, float yaw, float partialTick, PoseStack ps,
                       MultiBufferSource buffer, int light) {
        Vec3 vel = entity.getDeltaMovement();
        Vec3 fwd = new Vec3(vel.x, 0.0, vel.z);
        if (fwd.lengthSqr() < 1.0E-4) {
            return;
        }
        fwd = fwd.normalize();
        Vec3 right = fwd.cross(new Vec3(0.0, 1.0, 0.0));

        float age = entity.tickCount + partialTick;
        int life = Math.max(entity.getLife(), 1);
        float fadeOut = Mth.clamp((life - age) / 4.0F, 0.0F, 1.0F);
        float fadeIn = Mth.clamp(age / 2.0F, 0.0F, 1.0F);
        float alpha = fadeOut * fadeIn;
        if (alpha <= 0.01F) {
            return;
        }

        double hw = NexusConfig.waveWidth() * 0.5 * (0.7 + 0.05 * age);
        double hd = hw * 0.5; // dokunun en/boy orani 2:1
        PoseStack.Pose pose = ps.last();
        if (PortalRenderTypes.slashAvailable()) {
            // Anime tarzi enerji kesigi (hasar/carpisma mantigi degismedi; yalnizca gorunum)
            VertexConsumer sv = buffer.getBuffer(PortalRenderTypes.slash());
            float seed = ((entity.getId() * 41) % 100) / 100.0F;
            float[][] sl = {{0.0F, 1.0F, 0.8F}, {0.14F, 0.84F, 0.5F}};
            for (float[] l : sl) {
                float b = Mth.clamp(l[2] / 1.5F, 0.0F, 1.0F);
                double w = hw * l[1];
                double d = hd * l[1];
                shaderCorner(sv, pose, right, fwd, -w, d, l[0], 0.0F, 0.0F, alpha, b, seed);
                shaderCorner(sv, pose, right, fwd, w, d, l[0], 1.0F, 0.0F, alpha, b, seed);
                shaderCorner(sv, pose, right, fwd, w, -d, l[0], 1.0F, 1.0F, alpha, b, seed);
                shaderCorner(sv, pose, right, fwd, -w, -d, l[0], 0.0F, 1.0F, alpha, b, seed);
            }
            return;
        }
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(TEX));
        float[][] layers = {{-0.10F, 1.06F, 0.45F}, {0.0F, 1.0F, 0.95F}, {0.10F, 0.94F, 0.5F}};
        for (float[] l : layers) {
            quad(vc, pose, right, fwd, hw * l[1], hd * l[1], l[0], alpha * l[2]);
        }
    }

    private static void shaderCorner(VertexConsumer vc, PoseStack.Pose pose, Vec3 right, Vec3 fwd, double a, double f,
                                     float y, float u, float v, float visible, float power, float seed) {
        Vec3 p = right.scale(a).add(fwd.scale(f));
        vc.vertex(pose.pose(), (float) p.x, (float) p.y + y, (float) p.z)
                .color(0.0F, visible, power, seed) // R = 0: Nexus Dalgasi turu
                .uv(u, v)
                .endVertex();
    }

    /** u: soldan saga (right), v: 0 = on, 1 = arka. */
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, Vec3 right, Vec3 fwd, double hw, double hd,
                             float y, float alpha) {
        vert(vc, pose, right.scale(-hw).add(fwd.scale(hd)), y, 0.0F, 0.0F, alpha);
        vert(vc, pose, right.scale(hw).add(fwd.scale(hd)), y, 1.0F, 0.0F, alpha);
        vert(vc, pose, right.scale(hw).add(fwd.scale(-hd)), y, 1.0F, 1.0F, alpha);
        vert(vc, pose, right.scale(-hw).add(fwd.scale(-hd)), y, 0.0F, 1.0F, alpha);
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float y, float u, float v, float a) {
        vc.vertex(pose.pose(), (float) p.x, y + 0.0F, (float) p.z)
                .color(1.0F, 1.0F, 1.0F, a)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    @Override
    public boolean shouldRender(NexusWaveEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double x, double y, double z) {
        return true; // hizli ve genis oldugu icin kirpma yok
    }
}
