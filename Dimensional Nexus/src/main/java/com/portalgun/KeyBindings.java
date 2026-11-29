package com.portalgun;

import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    public static final KeyMapping OVERDRIVE =
            new KeyMapping("key.portalgun.overdrive", GLFW.GLFW_KEY_V, "key.categories.portalgun");

    /** Aktif portallari kapatir (varsayilan: B, ayarlardan degistirilebilir). */
    public static final KeyMapping CLOSE_PORTALS =
            new KeyMapping("key.portalgun.close_portals", GLFW.GLFW_KEY_B, "key.categories.portalgun");
}
