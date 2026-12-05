package com.portalgun;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Nexus Sword parcacik yardimcilari (hem istemci hem sunucu tarafi cagirabilir; addParticle istemcide etkilidir). */
public final class NexusFx {
    public static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.62F, 0.25F, 1.0F), 1.1F);
    public static final DustParticleOptions NEON = new DustParticleOptions(new Vector3f(0.85F, 0.5F, 1.0F), 0.9F);

    private NexusFx() {
    }

    /** Savrulurken kilicin onunde yay seklinde mor isik izi (istemci tarafi). */
    public static void swingTrail(LivingEntity entity) {
        Level level = entity.level();
        Vec3 look = entity.getLookAngle();
        Vec3 fwd = new Vec3(look.x, 0.0, look.z);
        if (fwd.lengthSqr() < 1.0E-4) {
            return;
        }
        fwd = fwd.normalize();
        Vec3 right = fwd.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 origin = entity.position().add(0.0, entity.getEyeHeight() * 0.72, 0.0);
        int n = 14;
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(-58.0 + i * 116.0 / (n - 1));
            double rad = 1.35 + level.random.nextDouble() * 0.7;
            Vec3 dir = fwd.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
            Vec3 p = origin.add(dir.scale(rad)).add(0.0, (level.random.nextDouble() - 0.5) * 0.35 - i * 0.012, 0.0);
            level.addParticle(i % 2 == 0 ? PURPLE : NEON, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, dir.x * 0.04, 0.02, dir.z * 0.04);
            }
        }
    }
}
