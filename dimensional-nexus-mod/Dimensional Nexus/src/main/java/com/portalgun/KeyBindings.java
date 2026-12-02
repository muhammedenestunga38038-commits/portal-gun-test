package com.portalgun;

import net.minecraft.client.KeyMapping;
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
}
