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

    /**
     * Boyutsal Kalkan durusu (3. sahis): kilic kolu one ve yukari kalkar (kilic dik), diger kol kalkani yonlendiren acik
     * avucla one uzanir. Oyun esya kullanirken yalnizca kullanan kolu pozladigindan iki kol da burada ayarlanir
     * (iki elli poz: kullanilmiyorken de bu poz en son uygulanir). Gecis NexusShieldFx.raise ile yumusaktir.
     */
    public static final HumanoidModel.ArmPose GUARD =
            HumanoidModel.ArmPose.create("PORTALGUN_SWORD_GUARD", true, (model, entity, arm) -> guard(model, entity, arm));

    private static void guard(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        float partial = Minecraft.getInstance().getFrameTime();
        float k = NexusShieldFx.raise(entity, partial);
        float ease = k * k * (3.0F - 2.0F * k);
        double now = entity.level().getGameTime() + partial;
        float breathe = Mth.sin((float) (now * 0.18)) * 0.02F * ease;
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart swordArm = right ? model.rightArm : model.leftArm;
        ModelPart offArm = right ? model.leftArm : model.rightArm;
        float side = right ? 1.0F : -1.0F;
        float aim = model.head.xRot * 0.35F;
        swordArm.xRot = -1.75F * ease + aim + breathe;
        swordArm.yRot = -0.30F * side * ease;
        swordArm.zRot = 0.08F * side * ease;
        offArm.xRot = -1.45F * ease + aim - breathe;
        offArm.yRot = 0.28F * side * ease;
        offArm.zRot = -0.10F * side * ease;
    }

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
