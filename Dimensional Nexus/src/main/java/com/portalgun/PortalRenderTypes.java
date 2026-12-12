package com.portalgun;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * Portal girdabi icin ozel render tipi (kendi shader'imiz). RenderStateShard'in korumali sabitlerine
 * erisebilmek icin RenderType'tan turetilmistir. Shader yuklenemediyse available() false doner ve
 * PortalRenderer eski dokulu goruntuye duser.
 */
public class PortalRenderTypes extends RenderType {
    public static ShaderInstance vortexShader;
    public static ShaderInstance slashShader;

    private PortalRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                              boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
        throw new IllegalStateException("Bu sinif ornek olusturmak icin degil");
    }

    private static final RenderType VORTEX = create("portalgun_vortex",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 256, false, true,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> vortexShader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    /** Nexus enerji kesigi (dalga ve Nexus Slash) icin render tipi. */
    private static final RenderType SLASH = create("portalgun_slash",
            DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS, 256, false, true,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> slashShader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    public static RenderType slash() {
        return SLASH;
    }

    public static boolean slashAvailable() {
        return slashShader != null;
    }

    public static RenderType vortex() {
        return VORTEX;
    }

    public static boolean available() {
        return vortexShader != null;
    }
}
