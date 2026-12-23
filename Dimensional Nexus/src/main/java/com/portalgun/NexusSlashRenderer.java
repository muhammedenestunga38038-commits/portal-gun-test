package com.portalgun;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Nexus Slash (Z) icin varlik cizicisi bilerek bos: tum gorunum (ucus, carpma, catlaklar) dunya gecisinde
 * NexusSlashFx tarafindan cizilir; boylece Energy Ring / Boyutsal Kalkan ile ayni sekil ve katman altyapisi kullanilir.
 */
public class NexusSlashRenderer extends EntityRenderer<NexusSlashEntity> {
    private static final ResourceLocation TEX = new ResourceLocation(PortalGunMod.MODID, "textures/entity/nexus_wave.png");

    public NexusSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(NexusSlashEntity entity) {
        return TEX;
    }

    @Override
    public boolean shouldRender(NexusSlashEntity entity, Frustum frustum, double x, double y, double z) {
        return false;
    }
}
