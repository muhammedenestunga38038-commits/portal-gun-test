package com.portalgun;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PortalGunMod.PORTAL.get(), PortalRenderer::new);
        event.registerEntityRenderer(PortalGunMod.NEXUS_WAVE.get(), NexusWaveRenderer::new);
        event.registerEntityRenderer(PortalGunMod.NEXUS_SLASH.get(), NexusSlashRenderer::new);
    }

    /** Portal girdabi shader'i. Yuklenemezse (eski GPU, shader hatasi) oyun cokmez; portal dokulu goruntuye duser. */
    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                            new ResourceLocation(PortalGunMod.MODID, "portal_vortex"),
                            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP),
                    shader -> PortalRenderTypes.vortexShader = shader);
        } catch (Exception e) {
            PortalRenderTypes.vortexShader = null;
            LOGGER.error("Portal girdabi shader'i yuklenemedi, dokulu portal kullanilacak", e);
        }
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                            new ResourceLocation(PortalGunMod.MODID, "nexus_slash"),
                            DefaultVertexFormat.POSITION_COLOR_TEX),
                    shader -> PortalRenderTypes.slashShader = shader);
        } catch (Exception e) {
            PortalRenderTypes.slashShader = null;
            LOGGER.error("Nexus kesik shader'i yuklenemedi, dokulu kesik kullanilacak", e);
        }
    }

    /** Nexus Sword HUD'u (yalnizca kilic elde iken cizer). */
    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("nexus_sword_hud", NexusHud::render);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KeyBindings.OVERDRIVE);
        event.register(KeyBindings.CLOSE_PORTALS);
        event.register(KeyBindings.OPEN_DISPLAY);
        for (net.minecraft.client.KeyMapping k : KeyBindings.ABILITIES) {
            event.register(k);
        }
    }
}
