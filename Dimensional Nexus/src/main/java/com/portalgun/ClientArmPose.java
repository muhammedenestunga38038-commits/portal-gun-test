package com.portalgun;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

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
        boolean od = entity instanceof Player p && PortalGunItem.isOverdrive(PortalGunItem.heldGun(p));
        float recoil = GunState.recoilKFor(entity.getId(), now);
        if (entity == mc.player) {
            float local = GunState.recoilK(now, od);
            recoil = Math.abs(local) > Math.abs(recoil) ? local : recoil;
        }
        // atista kollar kalkar, namlu yukselir; sonra sonumlu salinimla yerine oturur (Overdrive'da daha sert)
        float lift = recoil * 0.2F * (od ? 1.4F : 1.0F);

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
