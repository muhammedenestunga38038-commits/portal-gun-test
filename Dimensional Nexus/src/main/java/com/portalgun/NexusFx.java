package com.portalgun;

import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;

/** Nexus Sword parcacik renkleri (dalga, Nexus Slash ve yerdeki esya kivilcimlari icin). Sol tik efekti artik NexusStrikeFx. */
public final class NexusFx {
    public static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.62F, 0.25F, 1.0F), 1.1F);
    public static final DustParticleOptions NEON = new DustParticleOptions(new Vector3f(0.85F, 0.5F, 1.0F), 0.9F);

    private NexusFx() {
    }
}
