package com.portalgun;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.IKeyConflictContext;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    public static final KeyMapping OVERDRIVE =
            new KeyMapping("key.portalgun.overdrive", GLFW.GLFW_KEY_V, "key.categories.portalgun");

    /** Silahin buyuk dijital ekranini acar/kapatir (varsayilan: R). */
    public static final KeyMapping OPEN_DISPLAY =
            new KeyMapping("key.portalgun.open_display", GLFW.GLFW_KEY_R, "key.categories.portalgun");

    /** Aktif portallari kapatir (varsayilan: B, ayarlardan degistirilebilir). */
    public static final KeyMapping CLOSE_PORTALS =
            new KeyMapping("key.portalgun.close_portals", GLFW.GLFW_KEY_B, "key.categories.portalgun");

    /** Nexus Sword yetenek tuslari (yalnizca kilic elde iken etkin). Varsayilan: Z, C, X, V. */
    public static final IKeyConflictContext SWORD_CONTEXT = new NexusKeyContext();

    public static final KeyMapping[] ABILITIES = {
        new KeyMapping("key.portalgun.ability_z", SWORD_CONTEXT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.portalgun"),
        new KeyMapping("key.portalgun.ability_c", SWORD_CONTEXT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.portalgun"),
        new KeyMapping("key.portalgun.ability_x", SWORD_CONTEXT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.portalgun"),
        new KeyMapping("key.portalgun.ability_v", SWORD_CONTEXT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.portalgun"),
    };
}
