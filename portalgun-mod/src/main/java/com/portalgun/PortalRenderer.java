package com.portalgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Portali parlayan, donen girdapli oval bir doku olarak cizer (8 karelik animasyon). */
public class PortalRenderer extends EntityRenderer<PortalEntity> {
    private static final int FRAMES = 8;
    private static final ResourceLocation[] VIOLET = frames("portal_violet");
    private static final ResourceLocation[] PINK = frames("portal_pink");

    private static ResourceLocation[] frames(String name) {
        ResourceLocation[] arr = new ResourceLocation[FRAMES];
        for (int i = 0; i < FRAMES; i++) {
            arr[i] = new ResourceLocation(PortalGunMod.MODID, "textures/entity/" + name + "_" + i + ".png");
        }
        return arr;
    }

    public PortalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(PortalEntity entity) {
        return (entity.getColor() == PortalEntity.BLUE ? VIOLET : PINK)[0];
    }

    @Override
    public void render(PortalEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Direction n = entity.getNormal();
        Direction up = entity.getUp();
        Vec3 nv = new Vec3(n.getStepX(), n.getStepY(), n.getStepZ());
        Vec3 uv = new Vec3(up.getStepX(), up.getStepY(), up.getStepZ());
        Vec3 rv = nv.cross(uv);

        double time = entity.level().getGameTime() + partialTick;
        boolean boost = entity.isBoosted();
        int frame = ((int) (time * (boost ? 1.0 : 0.5))) % FRAMES;
        ResourceLocation tex = (entity.getColor() == PortalEntity.BLUE ? VIOLET : PINK)[frame];

        double pulse = 1.0 + (boost ? 0.05 : 0.025) * Math.sin(time * (boost ? 0.5 : 0.25));
        int alpha = (int) (235 + 20 * Math.sin(time * 0.17));
        // Dokuda oval, kenarlarin %88'ini kaplar; 0.5 x 1.0'lik portal icin tum kareyi buyut.
        double hw = (0.5 / 0.88) * pulse;
        double hh = (1.0 / 0.88) * pulse;
        Vec3 c = new Vec3(0.0, 0.05, 0.0); // varlik konumu portal merkezinin 0.05 altinda

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(tex));
        PoseStack.Pose pose = poseStack.last();
        vert(vc, pose, c.subtract(rv.scale(hw)).add(uv.scale(hh)), 0F, 0F, alpha, nv);
        vert(vc, pose, c.subtract(rv.scale(hw)).subtract(uv.scale(hh)), 0F, 1F, alpha, nv);
        vert(vc, pose, c.add(rv.scale(hw)).subtract(uv.scale(hh)), 1F, 1F, alpha, nv);
        vert(vc, pose, c.add(rv.scale(hw)).add(uv.scale(hh)), 1F, 0F, alpha, nv);
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float tu, float tv,
                             int alpha, Vec3 n) {
        vc.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z)
                .color(255, 255, 255, alpha)
                .uv(tu, tv)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), (float) n.x, (float) n.y, (float) n.z)
                .endVertex();
    }
}
