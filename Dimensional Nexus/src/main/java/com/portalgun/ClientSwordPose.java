package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * Nexus Slash enerji yukleme pozu (3. sahis): kilic tutan kol yukari-geriye kalkar ve enerji yogunlastikca titrer.
 * Pozun kendisi mod acilisinda olusturulur (ClientArmPose ile ayni sebep: enum genislemesi erken yapilmali).
 */
public class ClientSwordPose {
    public static void init() {
        // sinifi yukleyip pozu erkenden olusturmak yeterli
    }

    public static final HumanoidModel.ArmPose WINDUP =
            HumanoidModel.ArmPose.create("PORTALGUN_SWORD_WINDUP", false, (model, entity, arm) -> pose(model, entity, arm));

    private static void pose(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart part = right ? model.rightArm : model.leftArm;
        float side = right ? 1.0F : -1.0F;
        double now = entity.level().getGameTime() + Minecraft.getInstance().getFrameTime();
        float k = Math.max(0.0F, SwordState.windupProgress(entity.getId(), now));
        float ease = 1.0F - (1.0F - k) * (1.0F - k);
        float tremble = Mth.sin((float) (now * 2.6)) * 0.035F * k;
        part.xRot = -2.35F * ease + model.head.xRot * 0.2F + tremble;
        part.yRot = -0.3F * side * ease + tremble;
        part.zRot = 0.22F * side * ease;
    }
}
