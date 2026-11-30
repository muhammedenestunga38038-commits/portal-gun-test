package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/** Nexus Blaster icin iki elle tutus: tutma kolu kabzada, destek kolu on tutamakta. */
public class ClientArmPose {
    public static final HumanoidModel.ArmPose BLASTER =
            HumanoidModel.ArmPose.create("PORTALGUN_BLASTER", true, (model, entity, arm) -> pose(model, entity, arm));

    private static void pose(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart grip = right ? model.rightArm : model.leftArm;
        ModelPart support = right ? model.leftArm : model.rightArm;
        float side = right ? 1.0F : -1.0F;

        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        double now = entity.level().getGameTime() + partial;
        float recoil = GunState.fireKFor(entity.getId(), now);
        if (entity == mc.player) {
            recoil = Math.max(recoil, GunState.fireK(now));
        }
        recoil *= recoil;

        // Yururken / kosarken hafif yumusak salinim
        double speed = entity.getDeltaMovement().horizontalDistance();
        float rate = entity.isSprinting() ? 0.9F : 0.55F;
        float bob = (float) (Math.sin((entity.tickCount + partial) * rate) * Math.min(speed * 2.0, 0.6) * 0.06);

        float headX = model.head.xRot;
        float headY = model.head.yRot;
        float level = -1.5707964F; // kollar yatay ileri

        grip.yRot = -0.3F * side + headY;
        grip.xRot = level + headX + bob - recoil * 0.3F;
        grip.zRot = 0.0F;
        support.yRot = 0.72F * side + headY;
        support.xRot = level + headX - bob - recoil * 0.3F;
        support.zRot = 0.0F;
    }
}
