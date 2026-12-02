package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * Nexus Blaster icin iki elle tutus. Kollar gogus hizinda one uzanir: silah yuzu kapatmaz,
 * kavrama eli kabzada, destek eli on tutamagin altinda durur.
 * Acilar item modelindeki display donusumleriyle birlikte hesaplanmistir (silah namlusu hep ileri bakar).
 */
public class ClientArmPose {
    private static final float GRIP_ALPHA = 0.873F;  // kol kaldirma (rad) ~50 derece
    private static final float GRIP_PSI = 0.855F;    // kol ice donuk (rad)
    private static final float SUP_ALPHA = 0.873F;
    private static final float SUP_PSI = 0.524F;

    /**
     * HATA DUZELTMESI (ArrayIndexOutOfBoundsException: Index 10 out of bounds for length 10):
     * ArmPose, Forge tarafindan sonradan genisletilen bir enum. Vanilla'nin "switch" tablolari ilk oyuncu
     * cizildiginde 10 elemanla olusuyor; bizim poz bundan SONRA (ilk kez elde tutulunca) olusursa 11. eleman
     * tabloya sigmaz ve oyun coker. Bu yuzden init() mod acilisinda cagrilir (PortalGunMod).
     */
    public static void init() {
        // Sinifi yukleyip BLASTER pozunu erkenden olusturmak yeterli
    }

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
        float recoil = GunState.recoilKFor(entity.getId(), now);
        if (entity == mc.player) {
            recoil = Math.max(recoil, GunState.recoilK(now));
        }
        float lift = recoil * 0.16F; // atista kollar hafifce kalkar, namlu yukselir

        // Yururken / kosarken yumusak salinim
        double speed = entity.getDeltaMovement().horizontalDistance();
        float rate = entity.isSprinting() ? 0.9F : 0.55F;
        float bob = (float) (Math.sin((entity.tickCount + partial) * rate) * Math.min(speed * 2.0, 0.6) * 0.035);

        float headX = model.head.xRot;
        float headY = model.head.yRot;

        grip.xRot = -GRIP_ALPHA + headX + bob - lift;
        grip.yRot = -GRIP_PSI * side + headY;
        grip.zRot = 0.0F;
        support.xRot = -SUP_ALPHA + headX - bob - lift;
        support.yRot = SUP_PSI * side + headY;
        support.zRot = 0.0F;
    }
}
